package game.engine.buildings.misc;

import game.engine.colonist.UtopianDesign;
import game.engine.event.GameEventBus;
import game.engine.event.ScheduleRequest;
import game.engine.event.events.UtopianReady;
import game.engine.time.GameTime;
import game.engine.time.Tickable;

/**
 * One tube in a {@link Utopilab}: grows one utopian for {@link UtopianDesign#GROW_TICKS}, then fires
 * a {@code UtopianReady} event on the population bus. If they can't come out yet (no free home), it holds them and asks again every
 * {@link #CHECK_INTERVAL_TICKS}. Read by Swing, ticked by the clock, so synchronized.
 */
public class GrowthTube implements Tickable {

    public static final long CHECK_INTERVAL_TICKS = 60;

    private final Utopilab lab;
    private UtopianDesign design;
    private GameEventBus bus;
    private long startTick;
    private boolean waiting;

    GrowthTube(Utopilab lab) { this.lab = lab; }

    public synchronized boolean isEmpty() { return design == null; }

    public synchronized UtopianDesign getDesign() { return design; }

    /** Starts growing {@code design}. False if the tube is already in use. */
    public boolean start(UtopianDesign design, GameEventBus bus, long nowTick) {
        synchronized (this) {
            if (this.design != null) return false;
            this.design = design;
            this.bus = bus;
            this.startTick = nowTick;
            this.waiting = false;
        }
        bus.time().fire(new ScheduleRequest(this, CHECK_INTERVAL_TICKS));
        return true;
    }

    /** Empties the tube once its utopian has stepped out. */
    public synchronized void clear() {
        design = null;
        waiting = false;
    }

    @Override
    public long tick(GameTime time) {
        UtopianDesign ready;
        synchronized (this) {
            if (design == null) return -1;
            if (time.tick() - startTick < UtopianDesign.GROW_TICKS) return CHECK_INTERVAL_TICKS;
            ready = design;
        }
        bus.population().fire(new UtopianReady(this, ready, lab));
        synchronized (this) {
            if (design == null) return -1; // stepped out
            waiting = true;
            return CHECK_INTERVAL_TICKS;
        }
    }

    /** Percent grown, 0 to 100. */
    public synchronized int getProgress(long nowTick) {
        if (design == null) return 0;
        return (int) Math.min(100, (nowTick - startTick) * 100 / UtopianDesign.GROW_TICKS);
    }

    public synchronized String getStatus(long nowTick) {
        if (design == null) return "Empty";
        if (waiting) return design.getName() + ": waiting for a free home";
        return "Growing " + design.getName() + ": " + getProgress(nowTick) + "%";
    }
}
