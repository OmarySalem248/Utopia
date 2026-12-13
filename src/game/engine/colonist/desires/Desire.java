package game.engine.colonist.desires;

import game.engine.colonist.mind.Ref;
import game.engine.actions.colonistActions.genericMacroActions.MacroAction;
import game.engine.colonist.ActionManager;

/**
 * An indefinite mental note: something a Utopian wants beyond survival ("my home needs a table").
 * Noticed by a {@link Noticer}, kept in their {@link DesireSet} until it's fulfilled or no longer
 * wanted, and pursued off duty once nothing blocks it (see {@link DesireArbiter}). Unlike a ToDo it
 * has no due time and isn't queued as an action when noticed: they may want something long before
 * they can do anything about it.
 * <p>
 * To add a new kind of want: subclass this, add a {@link Noticer} that creates it, and register the
 * noticer in {@link NoticerRegistry}.
 */
public abstract class Desire {

    public static final int TICKS_PER_DAY = 1440;

    private final long noticedTick;
    private long cooldownUntil = -1;
    private boolean dropped = false;

    protected Desire(long noticedTick) {
        this.noticedTick = noticedTick;
    }

    /** Identifies this want, so the same note isn't made twice (e.g. "furnish:WoodenTable"). */
    public abstract String key();

    /**
     * What this desire is about, as the shared key the rest of the mind uses (the item wanted, a place),
     * or null if it isn't about one thing.
     */
    public Ref subject() { return null; }

    /** For the UI and timeline, e.g. "a Wooden table for their home". */
    public abstract String describe();

    /** Urgency when first noticed. Compared with the social battery's raw points (see {@link DesireArbiter}). */
    protected abstract int baseUrgency();

    /** How much urgency grows per full day it goes unfulfilled. */
    protected int growthPerDay() { return 0; }

    /** Urgency never grows past this. */
    protected int maxUrgency() { return 250; }

    /** How pressing this is now: base + growth per day since noticed, capped. */
    public int urgency(long now) {
        long days = Math.max(0, now - noticedTick) / TICKS_PER_DAY;
        return (int) Math.min(maxUrgency(), baseUrgency() + growthPerDay() * days);
    }

    /** Whether they still want it, judged from what they know (their own memory). False drops the note. */
    public abstract boolean stillWanted(ActionManager am);

    /** What stops them pursuing it right now, from their own memory and wallet; null if nothing. */
    protected abstract Blocker currentBlocker(ActionManager am);

    /** The blocker, cooldown first. */
    public final Blocker blocker(ActionManager am, long now) {
        if (now < cooldownUntil) return new Blocker.Cooldown(cooldownUntil);
        return currentBlocker(am);
    }

    /** The action that goes after it. Only called when {@link #blocker} is null. */
    public abstract MacroAction pursue(ActionManager am);

    /** A try didn't work out (sold out, nobody to serve them...): leave it for {@code ticks}. */
    public void failedAt(long tick, int ticks) { cooldownUntil = tick + ticks; }

    public long getNoticedTick() { return noticedTick; }
    public long getCooldownUntil() { return cooldownUntil; }

    /** Set when removed from its set, so buckets holding it can skip it lazily. */
    boolean isDropped() { return dropped; }
    void drop() { dropped = true; }

    @Override
    public String toString() { return describe(); }
}
