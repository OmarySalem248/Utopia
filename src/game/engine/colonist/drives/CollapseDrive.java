package game.engine.colonist.drives;

import game.engine.actions.colonistActions.genericMicroActions.ExhaustionSleepAction;
import game.engine.actions.colonistActions.genericMicroActions.SleepAction;
import game.engine.actions.queue.QueuedAction;
import game.engine.colonist.Tiredness;

/** Collapsed: sleep on the spot, food or not. Nothing else is considered. */
public final class CollapseDrive implements Drive {

    @Override
    public boolean consider(TickContext ctx) {
        if (ctx.tiredness != Tiredness.COLLAPSED || ctx.am.getQueue().isQueued(SleepAction.class)) return false;
        ctx.am.getQueue().add(new QueuedAction(new ExhaustionSleepAction(ctx.am), Priority.SLEEP, false, true));
        return true;
    }
}
