package game.engine.event;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class EventBusTest {

    interface Ping {}
    record A(int n) implements Ping {}
    record B(String s) implements Ping {}

    @Test
    void deliversOnlyToSubscribersOfThatClass() {
        EventBus<Ping> bus = new EventBus<>();
        List<Integer> as = new ArrayList<>();
        List<String> bs = new ArrayList<>();
        bus.subscribe(A.class, a -> as.add(a.n()));
        bus.subscribe(B.class, b -> bs.add(b.s()));
        bus.fire(new A(1));
        bus.fire(new B("x"));
        bus.fire(new A(2));
        assertEquals(List.of(1, 2), as);
        assertEquals(List.of("x"), bs);
    }

    @Test
    void subscribeAllSeesEveryEvent() {
        EventBus<Ping> bus = new EventBus<>();
        List<Ping> seen = new ArrayList<>();
        bus.subscribeAll(seen::add);
        bus.fire(new A(1));
        bus.fire(new B("x"));
        assertEquals(List.of(new A(1), new B("x")), seen);
    }

    @Test
    void firingWithNoSubscribersDoesNothing() {
        assertDoesNotThrow(() -> new EventBus<Ping>().fire(new A(1)));
    }

    @Test
    void concurrentFiresAreAllDelivered() throws InterruptedException {
        EventBus<Ping> bus = new EventBus<>();
        AtomicInteger count = new AtomicInteger();
        bus.subscribe(A.class, a -> count.incrementAndGet());
        ExecutorService pool = Executors.newFixedThreadPool(8);
        for (int i = 0; i < 8000; i++) pool.execute(() -> bus.fire(new A(0)));
        pool.shutdown();
        assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));
        assertEquals(8000, count.get());
    }

    @Test
    void queuedBusHoldsEventsUntilDrained() {
        QueuedEventBus<Ping> bus = new QueuedEventBus<>();
        List<Ping> seen = new ArrayList<>();
        bus.subscribeAll(seen::add);
        bus.fire(new A(1));
        bus.fire(new B("x"));
        assertTrue(seen.isEmpty());
        assertTrue(bus.hasPending());
        bus.drain();
        assertEquals(List.of(new A(1), new B("x")), seen);
        assertFalse(bus.hasPending());
    }

    @Test
    void eventsFiredWhileDrainingWaitForTheNextDrain() {
        QueuedEventBus<Ping> bus = new QueuedEventBus<>();
        List<Ping> seen = new ArrayList<>();
        bus.subscribe(A.class, a -> { seen.add(a); if (a.n() < 3) bus.fire(new A(a.n() + 1)); });
        bus.fire(new A(1));
        bus.drain();
        assertEquals(List.of(new A(1)), seen);
        bus.drain();
        assertEquals(List.of(new A(1), new A(2)), seen);
    }
}
