package game.engine.colonist;

import game.engine.actions.colonistActions.ColonistAction;
import game.engine.actions.colonistActions.genericMacroActions.FoodSearchAction;
import game.engine.actions.colonistActions.genericMicroActions.MoveAction;
import game.engine.actions.interactions.InteractAction;
import game.engine.actions.queue.ActionQueue;
import game.engine.actions.queue.QueuedAction;
import game.engine.buildings.Building;
import game.engine.colonist.drives.CollapseDrive;
import game.engine.colonist.drives.ExtremeEmotionDrive;
import game.engine.colonist.mood.reactions.ReactionRegistry;
import game.engine.colonist.drives.Drive;
import game.engine.colonist.drives.HungerDrive;
import game.engine.colonist.drives.LeisureDrive;
import game.engine.colonist.drives.Priority;
import game.engine.colonist.drives.SleepDrive;
import game.engine.colonist.drives.SocialDrive;
import game.engine.colonist.drives.TickContext;
import game.engine.colonist.drives.WorkDrive;
import game.engine.colonist.memory.ColonistMemory;
import game.engine.colonist.mind.Mind;
import game.engine.colonist.personality.PersonalityTraits;
import game.engine.colonist.topics.experience.BodyExperience;
import game.engine.colonist.topics.experience.Experience;
import game.engine.colonist.topics.experience.SocialExperience;
import game.engine.colonist.topics.experience.HomeExperience;
import game.engine.colonist.topics.experience.MoneyExperience;
import game.engine.colonist.topics.experience.WorldExperience;
import game.engine.colonist.desires.NoticerRegistry;
import game.engine.event.EventBus;
import game.engine.event.GameEventBus;
import game.engine.event.QueuedEventBus;
import game.engine.event.timeline.Category;
import game.engine.event.timeline.Importance;
import game.engine.event.timeline.TimelineEntry;
import game.engine.map.MemoryMap;
import game.engine.map.tiles.Tile;
import game.engine.time.GameTime;

import java.util.List;

/**
 * A Utopian's decision-making, once a tick: perceive (observe, drain their own bus of experiences), tick the
 * body (hunger, social battery, effects), decide (the drives in {@code engine.colonist.drives}, in order, while
 * awake), then act (the action queue). See docs/COLONIST_ACTIONS.md.
 */
public class ActionManager {

    private final ColonistAvatar colonistav;
    private final Colonist colonist;
    private final GameEventBus eventBus;
    private final ColonistMemory memory;
    private final ActionQueue queue = new ActionQueue(this);

    /** Ticks per +1 social battery while alone. TODO author: placeholder rate. */
    private static final int BATTERY_RECHARGE_INTERVAL = 10;
    private static final int HUNGER_INTERVAL = 30;        // ticks per +1 hunger
    private static final int HUNGER_INTERVAL_ASLEEP = 90; // ticks per +1 hunger while asleep

    // ----- Drives: what they weigh up each waking tick, in this order (see the drives package) -----
    private final WorkDrive work = new WorkDrive();
    private final LeisureDrive leisure = new LeisureDrive(this, work);
    private final HungerDrive hunger = new HungerDrive(leisure);
    private final ExtremeEmotionDrive emotion = new ExtremeEmotionDrive(leisure, ReactionRegistry.ALL);
    /** Asked in order; the first that returns true ends this tick's evaluation. */
    private final List<Drive> drives = List.of(
            new CollapseDrive(),               // collapsed: sleep on the spot
            hunger,                            // eat, order, or go looking for food
            leisure::windDown,                 // tired or due at work: put leisure down
            new SleepDrive(work, leisure),     // exhausted: home; at home and tired: bed
            emotion,                           // overwhelmed: whatever way of coping suits them
            work,                              // early leave, end of shift, quitting, setting off to work
            leisure,                           // off duty: a desire, or a park or cafe
            new SocialDrive());                // someone nearby: talk

    /**
     * This Utopian's own bus: experiences fired from any thread, delivered at the start of their next tick on
     * their own thread to whatever subscribed (the {@link Mind}'s topics and desires, the noticers).
     */
    private final QueuedEventBus<Experience> events = new QueuedEventBus<>();
    private boolean wasAtHome = false;
    private GameTime mentaltime = null;
    private final int handfull;

    public ActionManager(ColonistAvatar avatar, Tile startingTile, GameEventBus eventBus) {
        this.colonistav  = avatar;
        this.colonist    = avatar.getColonist();
        this.eventBus    = eventBus;
        MemoryMap memoryMap = new MemoryMap(startingTile);
        this.memory      = new ColonistMemory(memoryMap,eventBus,colonist.getTopics(),colonist.getRelationships(),colonist.getMood());
        this.handfull = (100 - colonist.getAge())*2;
        // Seeing a building for the first time (or a new one where another stood): a topic, and desires may wake
        memoryMap.setOnBuildingRemembered(snap -> experience(new WorldExperience.Saw(snap)));
        colonist.getWallet().setOnChange(() -> experience(new MoneyExperience.WalletChanged()));
        colonist.setExperienceSink(this::experience);

        // Who listens on their bus: the mind (topics and opinions, desire wake-ups) and the noticers
        getMind().subscribe(this, events);
        NoticerRegistry.subscribeAll(this, events);
        events.subscribeAll(e -> { if (e instanceof SocialExperience) hadCompany(mentaltime.tick()); });
    }

    /**
     * Something happened to this Utopian that can give them a topic, change their mind or wake a desire.
     * Safe from any thread: it goes on their own bus ({@link #events()}) and is handled at the start of their next tick.
     */
    public void experience(Experience experience) { events.fire(experience); }

    /** This Utopian's own bus of experiences. Fire with {@link #experience}; subscribe once, when they are made. */
    public EventBus<Experience> events() { return events; }

    // -------------------------------------------------------------------------
    // Accessors
    // -------------------------------------------------------------------------
    public Colonist getColonist()       { return colonist; }
    public ColonistAvatar getAvatar()   { return colonistav; }
    public ColonistStatus status()      { return colonistav.getStatus(); }
    public GameEventBus getEventBus()   { return eventBus; }
    public Tile getCurrentTile()        { return colonistav.getCurrentTile(); }
    public int getHandfull()            { return handfull; }

    public ColonistMemory getMemory()   { return memory; }
    public Mind getMind()               { return memory.getMind(); }
    public MemoryMap getMemoryMap()     { return memory.getMemoryMap(); }
    public boolean getSearching()       { return status().getisSearching(); }
    public GameTime getTime()           { return mentaltime; }
    public ActionQueue getQueue()       { return queue; }
    public boolean getWorkDone()        { return work.isDone(); }

    // -------------------------------------------------------------------------
    // Main run loop
    // -------------------------------------------------------------------------
    public void run(GameTime time, Tile location) {
        // Perceive: look around (who is in reach is kept up to date as people move), then take in what happened
        memory.observe(location.getCoords());
        this.mentaltime = time;
        memory.updateTime(mentaltime);
        noticeArrivals();
        events.drain();
        colonist.getMood().update(time.tick());
        work.wakeIfWorkDue(memory);

        // Body: needs that change awake or asleep
        tickBody(time, location);

        // Decide: the drives, in order, while awake
        if (!status().getIsAsleep()) {
            TickContext ctx = new TickContext(this, time, work.isDone());
            for (Drive drive : drives) {
                if (drive.consider(ctx)) break;
            }
        }

        // Act
        colonist.setStatus(queue.peek() != null ? queue.peek().toString() : "bored");
        queue.tick();
    }

    /** Arriving home is noticed from where they stand, not raised by an action. */
    private void noticeArrivals() {
        boolean atHome = status().getatHome();
        if (atHome && !wasAtHome) experience(new HomeExperience.ArrivedHome());
        wasAtHome = atHome;
    }

    private void tickBody(GameTime time, Tile location) {
        // Social battery recharges whenever nobody else shares our tile (asleep or not)
        if (time.tick() % BATTERY_RECHARGE_INTERVAL == 0 && location.getColonists().size() <= 1) {
            colonist.rechargeSocialBattery(1);
        }
        // Hunger rises over time (and with energy spent, see Colonist.modEnergy); a third as fast
        // asleep, where Colonist.modHunger also stops it at 50 (never famished in bed)
        int hungerInterval = status().getIsAsleep() ? HUNGER_INTERVAL_ASLEEP : HUNGER_INTERVAL;
        if (time.tick() % hungerInterval == 0) colonist.modHunger(1);
        feelLonely(time.tick());
        hunger.updateEffect(this, time);
        colonist.getEffects().tick(colonist, time.tick());
    }

    // ----- Loneliness -----
    /** Ticks without a conversation before they feel it, at neutral EXTROVERSION. TODO author: placeholders */
    private static final int LONELY_AFTER = 1440;
    /** ...fewer by this for each point of EXTROVERSION (more for introverts). */
    private static final int LONELY_PER_EXTROVERSION = 6;
    /** ...and then again this often until they talk to someone. */
    private static final int LONELY_AGAIN = 360;
    /** When they will next feel lonely; pushed back by every SocialExperience. */
    private long lonelyAt = Long.MIN_VALUE;

    private void feelLonely(long tick) {
        if (lonelyAt == Long.MIN_VALUE) hadCompany(tick); // just arrived in the world
        if (tick < lonelyAt) return;
        experience(new BodyExperience.Lonely());
        lonelyAt = tick + LONELY_AGAIN;
    }

    private void hadCompany(long tick) {
        lonelyAt = tick + LONELY_AFTER
                - (long) LONELY_PER_EXTROVERSION * colonist.getPersonality().getTrait(PersonalityTraits.EXTROVERSION);
    }

    // -------------------------------------------------------------------------
    // Timeline
    // -------------------------------------------------------------------------
    /** Put an entry on the timeline, through the event bus. */
    public void record(Importance importance, Category category, Colonist who, String text) {
        eventBus.timeline().fire(new TimelineEntry(mentaltime, importance, category, who, text));
    }

    /** Called by this colonist's action queues when an action finishes. */
    public void recordFinished(ColonistAction action) {
        String text = action.timelineText();
        if (text != null) record(action.timelineImportance(), action.timelineCategory(), colonist, text);
        if (action instanceof InteractAction interaction) interaction.recordRelationshipChanges(this);
    }

    // -------------------------------------------------------------------------
    // Sleep and moving home (used by actions and drives)
    // -------------------------------------------------------------------------
    public void sleep() { status().setSleep(true);  colonist.setAsleep(true); }
    public void wake()  { status().setSleep(false); colonist.setAsleep(false); }

    /** Head home, unless a food search is on (a home move would run alongside it and fight it) or a move is queued. */
    public void goHome() {
        if (queue.isQueued(FoodSearchAction.class)) return;
        Tile homeTile = getFirstTile(colonist.getDwelling());
        if (homeTile != null && !queue.isQueued(MoveAction.class)) {
            queue.add(new QueuedAction(new MoveAction(this, homeTile.getCoords()), Priority.MOVE, false, true));
        }
    }

    public Tile getFirstTile(Building building) {
        if (building == null) return null;
        if (building.getCoords().isEmpty()) return null;
        return building.getCoords().get(0);
    }

}
