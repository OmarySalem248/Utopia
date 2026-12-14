package game.engine.event;

import java.util.ArrayList;
import java.util.List;

/**
 * An {@link EventBus} that holds events until its owner calls {@link #drain()}. Anyone, on any thread,
 * can fire; the owner handles them on its own thread at a point of its choosing (a colonist does it at
 * the start of its tick). Events fired while draining wait for the next drain.
 */
public class QueuedEventBus<E> extends EventBus<E> {
    private final List<E> pending = new ArrayList<>();

    @Override
    public void fire(E event) {
        synchronized (pending) { pending.add(event); }
    }

    /** Delivers every event queued so far, in the order fired. */
    public void drain() {
        List<E> batch;
        synchronized (pending) {
            if (pending.isEmpty()) return;
            batch = new ArrayList<>(pending);
            pending.clear();
        }
        for (E event : batch) dispatch(event);
    }

    public boolean hasPending() {
        synchronized (pending) { return !pending.isEmpty(); }
    }
}
