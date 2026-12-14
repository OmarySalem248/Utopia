package game.engine.colonist.drives;

/**
 * One of the things a Utopian weighs up each waking tick (hunger, sleep, work, leisure, company). The
 * ActionManager asks its drives in a fixed order; each may queue actions.
 */
@FunctionalInterface
public interface Drive {

    /** @return true to stop here: nothing after this drive is considered this tick */
    boolean consider(TickContext ctx);
}
