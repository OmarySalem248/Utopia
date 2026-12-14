package game.engine.colonist.drives;

import game.engine.actions.colonistActions.genericMicroActions.SleepAction;
import game.engine.actions.queue.QueuedAction;
import game.engine.colonist.ActionManager;

/**
 * Exhausted: head home, even mid-shift (the move outranks work, so the WorkAction waits). At home and not fully
 * rested: go to bed, and consider nothing else this tick.
 */
public final class SleepDrive implements Drive {

    private final WorkDrive work;
    private final LeisureDrive leisure;

    public SleepDrive(WorkDrive work, LeisureDrive leisure) {
        this.work = work;
        this.leisure = leisure;
    }

    @Override
    public boolean consider(TickContext ctx) {
        ActionManager am = ctx.am;
        // After hunger: finding food comes first (goHome stands down during a food search)
        if (ctx.exhausted && !am.status().getatHome()) am.goHome();

        // Don't lie down if SleepAction would wake us straight away (rested enough + work to do),
        // otherwise a colonist at home sleeps/wakes every tick and never leaves for work.
        // Nor while just setting out for leisure (energy is still under 1000 at the door).
        boolean restedForWork = ctx.colonist.getEnergy() >= 900 && am.status().getshouldWork() && !work.isDone();
        if (am.status().getatHome() && ctx.colonist.getEnergy() < 1000 && !restedForWork && !ctx.seekingFood()
                && !am.getQueue().isQueued(SleepAction.class) && !leisure.isActive()) {
            am.getQueue().add(new QueuedAction(new SleepAction(am), Priority.SLEEP, false, true));
            return true;
        }
        return false;
    }
}
