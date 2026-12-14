package game.engine.buildings.workplaces;

import game.engine.colonist.career.job.FarmJob;
import game.engine.colonist.Colonist;
import game.engine.colonist.ColonistAvatar;
import game.engine.event.GameEventBus;
import game.engine.event.ScheduleRequest;
import game.engine.inventory.items.plant.Plant;
import game.engine.inventory.items.seed.Seed;
import game.engine.time.GameTime;
import game.engine.time.Tickable;

public class PlantIncubater implements Tickable {

    /** How often the clock ticks this incubator to grow the plant. Tend timing does NOT depend on it. */
    private static final long GROWTH_INTERVAL_TICKS = 60;
    private static final long DEATH_GRACE_TICKS   = 1440;
    private static final long DAY_TICKS           = 1440;

    private Plant plant;
    private Colonist assignedFarmer = null;

    // Tend timing is kept as absolute game ticks and compared against the GameTime the caller
    // passes in, so "every 60 minutes" means exactly 60 minutes, whenever anyone checks.
    private long lastTendTick = 0;      // when it was last tended (or planted)
    private long allowanceSinceTick = 0; // when today's tend allowance started (planting or midnight)
    private int lastResetDay = -1;      // calendar day the daily tend allowance was last refilled
    private int tendsDue = 0;
    private boolean tendSched = false;
    private  boolean harvSched = false;

    private boolean dead = false;
    private boolean scheduled = false; // true while a tick chain for this incubator is queued in the clock

    public PlantIncubater() {}

    public void plantSeed(Seed seed, GameEventBus eventBus, GameTime now) {
        this.plant = seed.createPlant();

        this.plant.beginGrowth();
        this.lastTendTick = now.tick();       // first tend is due one delay after planting
        this.allowanceSinceTick = now.tick();
        this.lastResetDay = now.day();
        this.tendsDue = plant.getDailyMain();
        this.dead = false;
        // If the previous plant's tick chain is still alive (harvested + replanted within
        // one tick interval), reuse it. Scheduling again would make this incubator tick
        // twice as often, and every replant would stack another chain on top.
        if (!scheduled) {
            scheduled = true;
            eventBus.time().fire(new ScheduleRequest(this, GROWTH_INTERVAL_TICKS));
        }
    }

    /** Clock callback: grows the plant and checks for neglect. */
    @Override
    public long tick(GameTime time) {
        if (dead || plant == null) {
            scheduled = false; // chain ends here
            return -1;
        }

        plant.tick();

        // Only neglect counts toward death — time a tend was due but not done
        if (needsTending(time) && time.tick() - tendDueSince() >= DEATH_GRACE_TICKS && !plant.isMatured()) {
            kill();
            scheduled = false;
            return -1;
        }

        return GROWTH_INTERVAL_TICKS;
    }

    /**
     * Refill the daily tend allowance when the calendar day has changed. Once today's tends
     * are used up the plant needs nothing until midnight, so the farmer can go home.
     * Runs lazily from every time-aware query, so it's exact whoever asks first.
     */
    private void syncDay(GameTime time) {
        if (plant == null || time == null) return;
        if (time.day() != lastResetDay) {
            lastResetDay = time.day();
            tendsDue = plant.getDailyMain();
            allowanceSinceTick = time.tick() - (time.hour() * 60L + time.minute()); // that midnight
        }
    }

    /** The moment the currently-needed tend became due. */
    private long tendDueSince() {
        return Math.max(lastTendTick + plant.getDelay(), allowanceSinceTick);
    }

    public boolean tendto(GameTime now) {
        if (!needsTending(now)) return false;
        tendsDue--;
        tendSched = false;
        lastTendTick = now.tick();
        return true;
    }

    public void setTendSched(boolean tendSched){
        this.tendSched = tendSched;
    }

    public boolean isTendSched() {
        return tendSched;
    }

    /** True if a tend is due right now: a tend is left today and the delay since the last one has passed. */
    public boolean needsTending(GameTime now) {
        if (dead || plant == null || now == null) return false;
        syncDay(now);
        return tendsDue > 0 && now.tick() - lastTendTick >= plant.getDelay();
    }

    public boolean canHarvest() {
        return plant != null && plant.isMatured() && !harvSched;
    }

    public void setHarvSched(boolean sched){
        harvSched = sched;
    }

    // Assignment
    public void assign(Colonist farmer)  {
        unassign(); // take it off the previous farmer's list first
        this.assignedFarmer = farmer;
        FarmJob job = (FarmJob) farmer.getJob();
        job.assignInc(this);
    }
    public void unassign()                     {
        if (assignedFarmer == null) return;
        // They may have changed jobs since
        if (assignedFarmer.getJob() instanceof FarmJob job) job.unassignInc(this);
        this.assignedFarmer = null;
    }
    public Colonist getAssignedFarmer()  { return assignedFarmer; }
    public boolean isAssigned()                { return assignedFarmer != null; }
    public boolean isAssignedTo(Colonist farmer) { return assignedFarmer == farmer; }

    public boolean isDead()  { return dead; }
    public boolean isEmpty() { return plant == null; }
    public Plant getPlant()  { return plant; }

    private void kill() {
        dead  = true;
        plant = null;
    }

    public void clear() {

        plant = null;
        // Keep the farmer: the assignment is the player's choice (IncPanel) and FarmJob
        // still lists this incubator, so it will be replanted by the same farmer.
        tendSched = false;
        harvSched = false;
        tendsDue = 0;
        dead = false;
    }

    /** True if any of today's tends are still left (due now or later today). */
    public boolean needsTendingToday(GameTime now) {
        if (dead || plant == null) return false;
        syncDay(now);
        return tendsDue > 0;
    }

    /**
     * Minutes from {@code now} until this incubator next needs the farmer:
     * harvest, the next tend today, or (if today's tends are done) midnight.
     */
    public int getTimeTill(GameTime now) {
        if (plant == null) return 0;
        if (plant.isMatured()) return 0;
        syncDay(now);
        // Growth advances once per growth tick, so this one is an upper bound
        long untilMature = (plant.getMATURE_AT() - plant.getProgress()) * GROWTH_INTERVAL_TICKS;
        long untilNext;
        if (tendsDue > 0) {
            untilNext = Math.max(0, lastTendTick + plant.getDelay() - now.tick());
        } else {
            untilNext = DAY_TICKS - (now.hour() * 60L + now.minute());
        }
        return (int) Math.max(0, Math.min(untilMature, untilNext));
    }

    public boolean isHarvSched() {
        return harvSched;
    }
}