package game.engine.event;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * A small typed event bus for one family of events ({@code E}): subscribers name the event class they
 * want and get it without casts. Dispatch is by the event's exact class, plus any {@link #subscribeAll}
 * listeners. Delivery is synchronous, on the thread that fires.
 *
 * <p>Colonist groups fire in parallel, so the listener lists are copy-on-write: firing is lock-free and
 * subscribing (rare) is safe at any time. Handlers that touch shared state must guard it themselves.
 */
public class EventBus<E> {
    private final Map<Class<?>, List<Consumer<Object>>> byType = new ConcurrentHashMap<>();
    private final List<Consumer<? super E>> all = new CopyOnWriteArrayList<>();

    /** Calls {@code handler} for every event of exactly this class. */
    @SuppressWarnings("unchecked")
    public <T extends E> void subscribe(Class<T> type, Consumer<? super T> handler) {
        byType.computeIfAbsent(type, k -> new CopyOnWriteArrayList<>()).add((Consumer<Object>) handler);
    }

    /** Calls {@code handler} for every event on this bus, whatever its class. */
    public void subscribeAll(Consumer<? super E> handler) {
        all.add(handler);
    }

    public void fire(E event) {
        dispatch(event);
    }

    /** Delivers {@code event} to its subscribers now, on this thread. */
    protected void dispatch(E event) {
        List<Consumer<Object>> handlers = byType.get(event.getClass());
        if (handlers != null) for (Consumer<Object> h : handlers) h.accept(event);
        for (Consumer<? super E> h : all) h.accept(event);
    }
}
