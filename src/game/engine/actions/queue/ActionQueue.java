package game.engine.actions.queue;

import game.engine.actions.colonistActions.ColonistAction;
import game.engine.actions.colonistActions.workAction.WorkAction;
import game.engine.actions.interactions.InteractAction;
import game.engine.colonist.ActionManager;

import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;

public class ActionQueue {

    // Currently executing actions (parallel-capable)
    private final List<QueuedAction> active = new ArrayList<>();

    // Waiting to execute
    private final PriorityQueue<QueuedAction> pending = new PriorityQueue<>();

    /** The colonist whose actions these are; finished actions go on their timeline. Null: not recorded. */
    private final ActionManager owner;

    public ActionQueue(ActionManager owner) {
        this.owner = owner;
    }

    public void add(QueuedAction action) {
        pending.add(action);
    }

    public void tick() {
        promoteFromPending();
        tickActive();

    }

    /** Move pending actions into active if slot is available. */
    private void promoteFromPending() {
        while (!pending.isEmpty()) {
            QueuedAction next = pending.peek();

            // Check if a non-interruptible non-parallel action is already running
            boolean blocked = active.stream()
                    .anyMatch(a -> !a.isParallel() && !a.isInterruptible());

            if (blocked && !next.isParallel()) break;

            // If higher priority interruptible action exists, bump it
            active.removeIf(a -> a.isInterruptible() && a.getPriority() < next.getPriority() && !next.isParallel());

            pending.poll();
            active.add(next);
        }
    }

    /** Tick all active actions, remove completed ones. */
    private void tickActive() {
        List<QueuedAction> completed = new ArrayList<>();
        for (QueuedAction qa : active) {
            boolean done = false;
            if (qa.getAction() instanceof ColonistAction ca) {
                done = ca.execute();
            } else if (qa.getAction() instanceof InteractAction ia) {
                done = ia.tick();
            }
            if (done) {
                completed.add(qa);
                if (owner != null) owner.recordFinished((ColonistAction) qa.getAction());
            }
        }
        active.removeAll(completed);
    }

    public boolean isQueued(Class<?> actionClass) {
        boolean inActive  = active.stream().anyMatch(q -> actionClass.isAssignableFrom(q.getAction().getClass()));
        boolean inPending = pending.stream().anyMatch(q -> actionClass.isAssignableFrom(q.getAction().getClass()));
        return inActive || inPending;
    }
    /** Whether this very action is running or waiting (a bumped action is neither). */
    public boolean contains(Object action) {
        return active.stream().anyMatch(q -> q.getAction() == action)
                || pending.stream().anyMatch(q -> q.getAction() == action);
    }

    public void clear() {
        active.clear();
        pending.clear();
    }
    public QueuedAction peek() {
        if (!active.isEmpty()) return active.get(0);
        return pending.isEmpty() ? null : pending.peek();
    }

    public WorkAction getWork() {
        for (QueuedAction action : active) {
            if (action.getAction() instanceof WorkAction work) return work;
        }
        for (QueuedAction action : pending) {
            if (action.getAction() instanceof WorkAction work) return work;
        }
        return null;
    }
    public ArrayList<String>  print() {
        ArrayList<String> actions = new ArrayList<>();
        for (QueuedAction action : active) {
                actions.add(action.getAction().toString());
        }
        return actions;
    }

    public boolean isEmpty() {
        return active.isEmpty() && pending.isEmpty();
    }
}