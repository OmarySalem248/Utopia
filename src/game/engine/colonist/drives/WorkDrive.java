package game.engine.colonist.drives;

import game.engine.actions.colonistActions.workAction.WorkAction;
import game.engine.actions.queue.ActionQueue;
import game.engine.actions.queue.QueuedAction;
import game.engine.colonist.ActionManager;
import game.engine.colonist.Colonist;
import game.engine.colonist.memory.ColonistMemory;
import game.engine.colonist.topics.experience.WorkExperience;
import game.engine.event.timeline.Category;
import game.engine.event.timeline.Importance;

/**
 * The job: leave early once there's nothing left to do, wrap up when the shift ends (and quit after too many unpaid
 * hours), and set off to work when the shift is on. Owns whether today's work is done.
 */
public final class WorkDrive implements Drive {

    private boolean done = false;

    /** Today's work is done (left early, or work that waits for its own reminders). */
    public boolean isDone() { return done; }

    /**
     * A work reminder is due (e.g. plants need tending again): back to work, even if asleep. SleepAction wakes a
     * colonist with work to do once they're rested enough. Called every tick.
     */
    public void wakeIfWorkDue(ColonistMemory memory) {
        if (done && memory.anyWorkToDo() != null) done = false;
    }

    @Override
    public boolean consider(TickContext ctx) {
        ActionManager am = ctx.am;
        ActionQueue queue = am.getQueue();
        Colonist colonist = ctx.colonist;
        boolean shift = am.status().getshouldWork();

        // Early leave: nothing left to do at work
        if (shift && !am.getSearching() && !done) {
            WorkAction current = queue.getWork();
            if (current != null && current.hasNothingLeftToDo()) {
                current.setReminder(colonist.getAssignedBuilding());
                done = true;
                // Not tired: the leisure drive decides where to go
                if (ctx.tired) am.goHome();
            }
        }

        // Shift over: wrap up once nothing is in hand, then head home
        if (!shift) {
            WorkAction current = queue.getWork();
            if (current != null && current.canStopNow()) {
                // Work with its own reminders stays off until it's next needed; other work simply resumes next shift
                if (current.setReminder(colonist.getAssignedBuilding())) done = true;
                current.setComplete(true);
                if (ctx.tired) am.goHome();
            }
            // Gone unpaid too long: quit once the shift is wrapped up
            if (colonist.wantsToQuit() && (queue.getWork() == null || queue.getWork().getComplete())) {
                String workplace = colonist.getAssignedBuilding().getName();
                colonist.unassignBuilding();
                am.experience(new WorkExperience.QuitJob());
                am.record(Importance.IMPORTANT, Category.JOB, colonist, "quit their job at " + workplace + " after "
                        + colonist.getUnpaidHours() + " unpaid hours");
            }
        }

        // Shift on: set off to work
        if (shift && !ctx.exhausted && !ctx.seekingFood() && !queue.isQueued(WorkAction.class) && !done) {
            queueWorkAction(am);
            am.experience(new WorkExperience.StartedWork());
        }
        return false;
    }

    private static void queueWorkAction(ActionManager am) {
        try {
            Class<? extends WorkAction> actionClass = am.getColonist().getProfession().getWorkAction();
            WorkAction workAction = actionClass.getDeclaredConstructor(ActionManager.class).newInstance(am);
            am.getQueue().add(new QueuedAction(workAction, Priority.WORK, true, false));
        } catch (NoSuchMethodException e) {
            throw new RuntimeException("Work action missing ActionManager constructor", e);
        } catch (Exception e) {
            throw new RuntimeException("Failed to queue work action", e);
        }
    }
}
