package game.engine.colonist;
import game.engine.actions.colonistActions.genericMicroActions.*;
import game.engine.actions.colonistActions.genericMicroActions.consumeActions.ConsumeAction;
import game.engine.actions.colonistActions.genericMacroActions.FoodSearchAction;
import game.engine.actions.colonistActions.genericMacroActions.OrderFoodAction;
import game.engine.buildings.Restaurant;
import game.engine.colonist.effects.*;



import game.engine.actions.colonistActions.workAction.WorkAction;
import game.engine.event.events.ColonistObserveEvent;
import game.engine.event.GameEvent;
import game.engine.event.GameEventType;
import game.engine.actions.colonistActions.genericMacroActions.RecreationAction;
import game.engine.actions.interactions.ChitChatAction;
import game.engine.actions.interactions.CoworkerInteract;
import game.engine.actions.interactions.ArgueAction;
import game.engine.actions.interactions.FlirtAction;
import game.engine.actions.interactions.InteractAction;
import game.engine.colonist.memory.search.SearchResult;
import game.engine.map.tiles.BuildingSnapshot;
import game.engine.actions.queue.ActionQueue;
import game.engine.actions.queue.QueuedAction;
import game.engine.buildings.Building;
import game.engine.buildings.BuildingType;
import game.engine.colonist.memory.ColonistMemory;
import game.engine.event.GameEventBus;
import game.engine.event.timeline.Category;
import game.engine.event.timeline.Importance;
import game.engine.event.timeline.TimelineEntry;
import game.engine.actions.colonistActions.ColonistAction;
import game.engine.inventory.items.*;
import game.engine.inventory.items.consumable.Consumable;
import game.engine.map.GameMap;
import game.engine.map.MemoryMap;
import game.engine.map.tiles.Tile;
import game.engine.time.GameTime;

import game.engine.actions.colonistActions.genericMacroActions.MacroAction;
import game.engine.colonist.desires.Desire;
import game.engine.colonist.desires.DesireAction;
import game.engine.colonist.desires.DesireArbiter;
import game.engine.colonist.desires.DesireSet;
import game.engine.colonist.desires.NoticeTrigger;
import game.engine.colonist.desires.Noticer;
import game.engine.colonist.desires.NoticerRegistry;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import game.engine.colonist.topics.experience.Experience;
import game.engine.colonist.topics.experience.OpinionShaper;
import game.engine.colonist.topics.experience.WorkExperience;
import game.engine.colonist.topics.experience.WorldExperience;

public class ActionManager {


    private final ColonistAvatar colonistav;
    private final Colonist colonist;
    private final GameEventBus eventBus;
    private final ColonistMemory memory;
    private final ActionQueue queue = new ActionQueue(this);


    private static final int PRIORITY_SEARCH = 15;
    private static final int PRIORITY_MOVE   = 10;
    private static final int PRIORITY_WORK   = 5;
    private static final int PRIORITY_RECREATION = 4;
    private static final int PRIORITY_SOCIAL = 3;

    /** Ticks per +1 social battery while alone. TODO author: placeholder rate. */
    private static final int BATTERY_RECHARGE_INTERVAL = 10;

    private static final int PRIORITY_FOOD = 12;   // over moves home (10) and work
    private static final int HUNGER_INTERVAL = 30;        // ticks per +1 hunger
    private static final int HUNGER_INTERVAL_ASLEEP = 90; // ticks per +1 hunger while asleep
    private static final int ORDER_COOLDOWN = 60;  // ticks between orders at a restaurant
    private long lastOrderTick = -ORDER_COOLDOWN;

    private RecreationAction recreation = null;

    // ----- Desires: indefinite mental notes (see the desires package) -----
    private final DesireArbiter desireArbiter = new DesireArbiter();
    /** The action going after a desire right now, or null. */
    private MacroAction desireAction = null;
    /** Triggers fired since the last tick, possibly from other threads (wallet), handled on ours. */
    private final List<Experience> pendingExperiences = new ArrayList<>();
    private volatile ColonistTaste taste = ColonistTaste.random(ThreadLocalRandom.current());
    private final Set<NoticeTrigger> pendingTriggers = EnumSet.noneOf(NoticeTrigger.class);
    private final Set<BuildingType> newlyRemembered = EnumSet.noneOf(BuildingType.class);
    private boolean wasAtHome = false;

    private boolean workDone = false;
    private GameTime mentaltime = null;

    private ArrayList<Tile> interactable;

    private MemoryMap memoryMap;

    private int handfull;

    // Search state
    private ItemType searchingFor = null;
    private BuildingType searchSource = null;

    public ActionManager(ColonistAvatar avatar, Tile startingTile, GameEventBus eventBus) {
        this.colonistav  = avatar;
        this.colonist    = avatar.getColonist();
        this.eventBus    = eventBus;
        memoryMap = new MemoryMap(startingTile);
        this.memory      = new ColonistMemory(memoryMap,eventBus,colonist.getTopics(),colonist.getRelationships());
        this.handfull = (100 - colonist.getAge())*2;
        memoryMap.setOnBuildingRemembered(snap -> {
            // Seeing a building for the first time (or a new one where another stood) gives a topic
            experience(new WorldExperience.Saw(snap));
            synchronized (pendingTriggers) {
                newlyRemembered.add(snap.type());
                pendingTriggers.add(NoticeTrigger.BUILDING_REMEMBERED);
            }
        });
        colonist.getWallet().setOnChange(() -> notice(NoticeTrigger.WALLET_CHANGED));
        colonist.setOnWorkHour(paid -> experience(new WorkExperience.WorkedHour(paid)));
    }

    /**
     * Something happened that can give this Utopian a topic or change their mind about one. Safe from any
     * thread: it is applied by {@link OpinionShaper} at the start of their next tick, on their own thread.
     * Every opinion change from experience goes through here.
     */
    public void experience(Experience experience) {
        synchronized (pendingExperiences) { pendingExperiences.add(experience); }
    }

    private void processExperiences(long tick) {
        List<Experience> batch;
        synchronized (pendingExperiences) {
            if (pendingExperiences.isEmpty()) return;
            batch = new ArrayList<>(pendingExperiences);
            pendingExperiences.clear();
        }
        for (Experience e : batch) {
            OpinionShaper.react(e, memory.getTopics(), taste, colonist.getPersonality(), tick);
        }
    }

    public ColonistTaste getTaste() { return taste; }
    public void setTaste(ColonistTaste taste) { this.taste = taste == null ? ColonistTaste.neutral() : taste; }

    /** Fire a notice trigger; handled at the start of this colonist's next tick, on their own thread. */
    public void notice(NoticeTrigger trigger) {
        synchronized (pendingTriggers) { pendingTriggers.add(trigger); }
    }

    /** Runs the noticers for whatever happened since last tick, and wakes desires it may have unblocked. */
    private void processNotices(GameTime time) {
        boolean atHome = status().getatHome();
        if (atHome && !wasAtHome) notice(NoticeTrigger.ARRIVED_HOME);
        wasAtHome = atHome;

        EnumSet<NoticeTrigger> fired;
        EnumSet<BuildingType> types;
        synchronized (pendingTriggers) {
            if (pendingTriggers.isEmpty()) return;
            fired = EnumSet.copyOf(pendingTriggers);
            types = newlyRemembered.isEmpty() ? EnumSet.noneOf(BuildingType.class) : EnumSet.copyOf(newlyRemembered);
            pendingTriggers.clear();
            newlyRemembered.clear();
        }
        DesireSet desires = memory.getDesires();
        long now = time.tick();
        for (BuildingType type : types) desires.onBuildingRemembered(type, this, now);
        if (fired.contains(NoticeTrigger.WALLET_CHANGED)) desires.onWalletChanged(colonist.getWallet().getBalance(), this, now);
        for (NoticeTrigger trigger : fired) {
            for (Noticer noticer : NoticerRegistry.forTrigger(trigger)) noticer.notice(this, desires, time);
        }
    }

    private boolean desireActive() {
        return desireAction != null && !desireAction.getComplete();
    }

    // -------------------------------------------------------------------------
    // Accessors
    // -------------------------------------------------------------------------
    public Colonist getColonist()       { return colonist; }
    public ColonistAvatar getAvatar()   { return colonistav; }
    public ColonistStatus status()      { return colonistav.getStatus(); }
    public GameEventBus getEventBus()   { return eventBus; }
    public Tile getCurrentTile()        { return colonistav.getCurrentTile(); }
    public int getHandfull() {return handfull;}

    public ColonistMemory getMemory()   { return memory; }
    public boolean getSearching()       { return status().getisSearching(); }
    public GameTime getTime()           { return mentaltime; }
    public ActionQueue getQueue()       { return queue; }
    public boolean getWorkDone()        { return workDone; }


    // -------------------------------------------------------------------------
    // Main run loop
    // -------------------------------------------------------------------------
    public void run(GameTime time, Tile location) {
        memory.observe(location.getCoords());
        eventBus.fire(new GameEvent<>(GameEventType.COLONIST_OBSERVE, new ColonistObserveEvent(this,location)));
        this.mentaltime = time;
        memory.updateTime(mentaltime);
        processNotices(time);
        processExperiences(time.tick());

        // Work reminder due (e.g. plants need tending again) — back to work, even if asleep:
        // SleepAction wakes a colonist with work to do once they're rested enough.
        if (workDone && memory.anyWorkToDo() != null) {
            workDone = false;
        }

        // Social battery recharges whenever nobody else shares our tile (asleep or not)
        if (time.tick() % BATTERY_RECHARGE_INTERVAL == 0 && location.getColonists().size() <= 1) {
            colonist.rechargeSocialBattery(1);
        }

        // Hunger rises over time (and with energy spent, see Colonist.modEnergy); a third as fast
        // asleep, where Colonist.modHunger also stops it at 50 (never famished in bed)
        int hungerInterval = status().getIsAsleep() ? HUNGER_INTERVAL_ASLEEP : HUNGER_INTERVAL;
        if (time.tick() % hungerInterval == 0) colonist.modHunger(1);
        updateHungerEffect(time);
        colonist.getEffects().tick(colonist, time.tick());

        if (!status().getIsAsleep()) {
            evaluatePriorities(time);

            // Top queued action drives destination
            var top = queue.peek();
            if (top != null && top.getDestination() != null) {

            }

        }
        if(queue.peek() != null){
            colonist.setStatus(queue.peek().toString());
        }else{
            colonist.setStatus("bored");
        }

        queue.tick();

    }

    // -------------------------------------------------------------------------
    // Priority evaluation
    // -------------------------------------------------------------------------
    private void evaluatePriorities(GameTime time) {
        boolean onDuty = status().getshouldWork() && !workDone;
        boolean tired = isTired(time);

        // -1. Collapsed: sleep on the spot, food or not
        Tiredness tiredness = colonist.getTiredness();
        if (tiredness == Tiredness.COLLAPSED && !queue.isQueued(SleepAction.class)) {
            queue.add(new QueuedAction(new ExhaustionSleepAction(this), Integer.MAX_VALUE, false, true));
            return;
        }
        boolean exhausted = tiredness == Tiredness.EXHAUSTED || tiredness == Tiredness.COLLAPSED;

        // Hunger: each level also does what the levels below it do
        HungerLevel hunger = colonist.getHungerLevel();
        boolean hasFood = colonist.getInventory().hasType(ItemType.FOOD);
        boolean seekingFood = queue.isQueued(FoodSearchAction.class);
        if (hunger.compareTo(HungerLevel.PECKISH) >= 0 && hasFood && !queue.isQueued(ConsumeAction.class)) {
            List<ItemStack> food = colonist.getInventory().getByType(ItemType.FOOD);
            queue.add(new QueuedAction(
                    new ConsumeAction(this, (Consumable) food.get(0).getItem()),
                    PRIORITY_WORK, true, false));
            colonist.getInventory().remove(food.get(0).getItem(), 1);
        }
        Building here = getCurrentTile().getBuilding();
        // Off duty only: work would walk them out mid-order (famished workers leave work via the food search).
        // Not at their own workplace: staff eat staff meals on shift, and off shift there's usually nobody to serve them
        if (hunger.compareTo(HungerLevel.HUNGRY) >= 0 && !seekingFood && !onDuty
                && here instanceof Restaurant restaurant && restaurant != colonist.getAssignedBuilding()
                && restaurant.isManned(time.tick())
                && !queue.isQueued(OrderFoodAction.class)
                && time.tick() - lastOrderTick >= ORDER_COOLDOWN) {
            // Parallel and not interruptible: whatever brought them here (recreation) carries on
            queue.add(new QueuedAction(new OrderFoodAction(this, restaurant), PRIORITY_WORK, true, false));
            lastOrderTick = time.tick();
        }
        // Famished with nothing on them: go looking, even mid-shift (once the work can be put down).
        // Not while a recent search came up empty; then the hunger effect applies instead.
        if (hunger == HungerLevel.FAMISHED && !hasFood && !seekingFood
                && !memory.isTypeOnCooldown(ItemType.FOOD, time.tick())) {
            WorkAction work = queue.getWork();
            if (work == null || work.canStopNow()) {
                if (work != null) {
                    // Not workDone: once fed they head back (an empty workplace sends them off again via early leave)
                    work.setReminder(colonist.getAssignedBuilding());
                    work.setComplete(true);
                }
                if (recreation != null) recreation.setComplete(true);
                queue.add(new QueuedAction(new FoodSearchAction(this), PRIORITY_FOOD, false, true));
            }
            seekingFood = true; // also while waiting to put work down: no sleeping, no new work
        }

        // Exhausted: head home, even mid-shift (the move outranks work, so the WorkAction waits).
        // After the hunger check: finding food comes first (goHome stands down during a food search).
        if (exhausted && !status().getatHome()) goHome();

        // 0. Leave recreation when tired (home to sleep) or when work is due
        if (recreation != null && !recreation.getComplete() && queue.isQueued(RecreationAction.class)
                && (tired || onDuty)) {
            recreation.setComplete(true);
            if (tired) goHome();
        }
        // ...and the same for going after a desire, once it can be put down
        if (desireActive() && (tired || onDuty)
                && (!(desireAction instanceof DesireAction da) || da.canStopNow())) {
            desireAction.setComplete(true);
            if (tired) goHome();
        }

        // 1. Sleep
        // Don't lie down if SleepAction would wake us straight away (rested enough + work to do),
        // otherwise a colonist at home sleeps/wakes every tick and never leaves for work.
        // Nor while just setting out for recreation (energy is still under 1000 at the door).
        boolean restedForWork = colonist.getEnergy() >= 900 && status().getshouldWork() && !workDone;
        if (status().getatHome() && colonist.getEnergy() < 1000 && !restedForWork && !seekingFood
                && !queue.isQueued(SleepAction.class) && !queue.isQueued(RecreationAction.class) && !desireActive()) {
            Tile homeTile = getFirstTile(colonist.getDwelling());
            queue.add(new QueuedAction(
                    new SleepAction(this), Integer.MAX_VALUE, false, true));
            return;
        }



        // 4. Early leave check
        if (status().getshouldWork() && !getSearching() && !workDone) {
            WorkAction currentWork = queue.getWork();
            if (currentWork != null && currentWork.hasNothingLeftToDo()) {
                currentWork.setReminder(colonist.getAssignedBuilding());
                workDone = true;
                // Not tired: the recreation step below decides where to go
                if (tired) goHome();
            }
        }

        // Shift over: wrap up once nothing is in hand, then head home.
        if (!status().getshouldWork()) {
            WorkAction currentWork = queue.getWork();
            if (currentWork != null && currentWork.canStopNow()) {
                // Work with its own reminders stays off until it's next needed;
                // other work simply resumes next shift.
                if (currentWork.setReminder(colonist.getAssignedBuilding())) workDone = true;
                currentWork.setComplete(true);
                // Not tired: the recreation step below decides where to go
                if (tired) goHome();
            }
            // Gone unpaid too long: quit once the shift is wrapped up
            if (colonist.wantsToQuit() && (queue.getWork() == null || queue.getWork().getComplete())) {
                String workplace = colonist.getAssignedBuilding().getName();
                colonist.unassignBuilding();
                record(Importance.IMPORTANT, Category.JOB, colonist, "quit their job at " + workplace + " after "
                        + colonist.getUnpaidHours() + " unpaid hours");
            }
        }

        // 5. Work
        if (status().getshouldWork() && !exhausted && !seekingFood
                && !queue.isQueued(WorkAction.class) && !workDone) {

            queueWorkAction();
            experience(new WorkExperience.StartedWork());

        }

        // 7. Recreation: off duty, not tired, and not still wrapping up a shift
        // (after an early leave the WorkAction stays queued, as it did when they walked home)
        boolean wrappingUp = !workDone && queue.isQueued(WorkAction.class);
        if (!onDuty && !wrappingUp && !seekingFood && !queue.isQueued(RecreationAction.class) && !desireActive()) {
            if (tired) {
                if (!status().getatHome()) goHome();
            } else if (!pursueDesire(time)) {
                seekRecreation(time);
            }
        }

        // 8. Social
        checkSocialOpportunities(time);

    }

    /**
     * Famished and the last food search failed: the hunger effect for this tier (over 90 extreme
     * starvation, over 75 starvation, else hunger). Gone once hunger is back to 50 or less.
     */
    private void updateHungerEffect(GameTime time) {
        EffectsManager effects = colonist.getEffects();
        int hunger = colonist.getHunger();
        if (hunger <= 50) {
            effects.remove(HungerEffect.class); // fed again (removes the starvation tiers too)
            return;
        }
        // Still famished but searching again: keep whatever effect they have
        if (!memory.isTypeOnCooldown(ItemType.FOOD, time.tick())) return;
        HungerEffect tier = hunger > 90 ? new ExtremeStarvationEffect()
                          : hunger > 75 ? new StarvationEffect()
                          : new HungerEffect();
        if (effects.has(tier.getClass())) return;
        effects.remove(HungerEffect.class);
        effects.add(tier);
        if (tier instanceof ExtremeStarvationEffect) record(Importance.URGENT, Category.HEALTH, colonist, "is starving to death");
        else if (tier instanceof StarvationEffect) record(Importance.URGENT, Category.HEALTH, colonist, "has started to starve");
        else record(Importance.NOTABLE, Category.HEALTH, colonist, "is going hungry");
    }

    // -------------------------------------------------------------------------
    // Timeline
    // -------------------------------------------------------------------------
    /** Put an entry on the timeline, through the event bus. */
    public void record(Importance importance, Category category, Colonist who, String text) {
        eventBus.fire(new GameEvent<>(GameEventType.TIMELINE,
                new TimelineEntry(mentaltime, importance, category, who, text)));
    }

    /** Called by this colonist's action queues when an action finishes. */
    public void recordFinished(ColonistAction action) {
        String text = action.timelineText();
        if (text != null) record(action.timelineImportance(), action.timelineCategory(), colonist, text);
        if (action instanceof InteractAction interaction) interaction.recordRelationshipChanges(this);
    }

    /** Tired enough to head home when off duty: the night threshold only counts from 22:00 to 06:00. */
    private boolean isTired(GameTime time) {
        return switch (colonist.getTiredness()) {
            case RESTED -> false;
            case NIGHT_TIRED -> time.hour() >= 22 || time.hour() < 6;
            case TIRED, EXHAUSTED, COLLAPSED -> true;
        };
    }

    // -------------------------------------------------------------------------
    // Recreation
    // -------------------------------------------------------------------------
    /**
     * 6.5 Desires: go after the most urgent desire nothing blocks, unless the arbiter prefers
     * recreation (by default, while the social battery is above its urgency). True if one was queued.
     */
    private boolean pursueDesire(GameTime time) {
        Desire desire = memory.getDesires().best(this, time.tick());
        if (desire == null || !desireArbiter.prefersDesire(desire, colonist, time.tick())) return false;
        desireAction = desire.pursue(this);
        queue.add(new QueuedAction(desireAction, PRIORITY_RECREATION, false, true));
        return true;
    }

    /** Head for the nearest remembered park or cafe; with none in memory, go home. */
    private void seekRecreation(GameTime time) {
        // Memory first, so a park or cafe spotted since a failed search is used straight away
        BuildingSnapshot venue = getMemoryMap().nearestBuilding(BuildingType.RECREATION, getCurrentTile().getCoords());
        if (venue == null) {
            if (!memory.isRecreationOnCooldown(time.tick())) {
                memory.recordRecreationSearch(SearchResult.FAILED, time.tick(), null);
            }
            if (!status().getatHome()) goHome();
            return;
        }
        memory.recordRecreationSearch(SearchResult.SUCCESS, time.tick(), getMemoryMap().getTile(venue.coords()));
        recreation = new RecreationAction(this, venue);
        queue.add(new QueuedAction(recreation, PRIORITY_RECREATION, false, true));
    }

    // -------------------------------------------------------------------------
    // Search arrival
    // -------------------------------------------------------------------------

    // -------------------------------------------------------------------------
    // Search initiation
    // -------------------------------------------------------------------------



    public void clearSearch() {
        status().setIsSearching(false);
        searchingFor = null;
        searchSource = null;
    }

    // -------------------------------------------------------------------------
    // Destination management
    // -------------------------------------------------------------------------




    // -------------------------------------------------------------------------
    // Social
    // -------------------------------------------------------------------------
    private void checkSocialOpportunities(GameTime time) {
        // How often a pair talks is up to their Relationship's cooldown (see InteractAction.claim)
        if (colonist.isInteractingAt(time.tick())) return;
        // Anyone on the 3x3 tiles around us (from the observe pass), not just our own tile
        List<Tile> nearby = getNearbyTiles();
        Building here = getCurrentTile() != null ? getCurrentTile().getBuilding() : null;
        for (Tile tile : nearby) {
            if (tile == null) continue;
            // Walls between: only talk to someone in the same building, or both outdoors (null == null)
            if (tile.getBuilding() != here) continue;
            for (ColonistAvatar other : tile.getColonists()) {
                if (other == colonistav || other.getStatus().getIsAsleep()) continue;
                Colonist them = other.getColonist();
                // Both in their shared workplace: talk shop instead of small talk
                boolean coworkers = here != null && colonist.getAssignedBuilding() == here
                        && them.getAssignedBuilding() == here;
                // Attracted and single: sometimes a flirt instead; disliking them: sometimes an argument
                InteractAction chat = FlirtAction.wantsToFlirt(colonist, them, ThreadLocalRandom.current())
                        ? new FlirtAction(colonist, them)
                        : ArgueAction.wantsToArgue(colonist, them, ThreadLocalRandom.current())
                        ? new ArgueAction(colonist, them)
                        : coworkers
                        ? new CoworkerInteract(colonist, them)
                        : new ChitChatAction(colonist, them);
                if (chat.claim(time.tick())) {
                    queue.add(new QueuedAction(chat, PRIORITY_SOCIAL, true, true));
                    return; // one conversation at a time
                }
                // Busy or on cooldown with this one: try the next person nearby
            }
        }
    }

    // -------------------------------------------------------------------------
    // Sleep
    // -------------------------------------------------------------------------
    public void sleep() { status().setSleep(true);  colonist.setAsleep(true); }
    public void wake()  { status().setSleep(false); colonist.setAsleep(false); }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------
    private void queueWorkAction() {
        try {
            Class<? extends WorkAction> actionClass = colonist.getProfession().getWorkAction();
            WorkAction workAction = actionClass
                    .getDeclaredConstructor(ActionManager.class).newInstance(this);
            queue.add(new QueuedAction(workAction, PRIORITY_WORK, true, false));
        } catch (NoSuchMethodException e) {
            throw new RuntimeException("Work action missing ActionManager constructor", e);
        } catch (Exception e) {
            throw new RuntimeException("Failed to queue work action", e);
        }
    }

    private void goHome() {
        // Finding food comes first; a queued home move would run alongside the search and fight it
        if (queue.isQueued(FoodSearchAction.class)) return;
        Tile homeTile = getFirstTile(colonist.getDwelling());
        if (homeTile != null && !queue.isQueued(MoveAction.class)) {
            queue.add(new QueuedAction(new MoveAction(this, homeTile.getCoords()), PRIORITY_MOVE, false, true));
        }
    }

    public Tile getFirstTile(Building building) {
        if (building == null) return null;
        if (building.getCoords().isEmpty()) return null;
        return building.getCoords().get(0);
    }

    public MemoryMap getMemoryMap() {
        return memory.getMemoryMap();
    }

    public void setInteractable(ArrayList<Tile> tiles) {
        this.interactable = tiles;
    }

    /** The 3x3 tiles around us from the last observe pass (just our own tile before the first). */
    public List<Tile> getNearbyTiles() {
        return interactable != null ? interactable : List.of(getCurrentTile());
    }


}