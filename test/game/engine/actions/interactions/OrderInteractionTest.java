package game.engine.actions.interactions;

import game.engine.buildings.recreation.Cafe;
import game.engine.colonist.Colonist;
import game.engine.colonist.career.profession.ProfessionRegistry;
import game.engine.colonist.personality.Personality;
import game.engine.colonist.personality.PersonalityTraits;
import game.engine.event.GameEventBus;
import game.engine.event.events.OrderPlacedEvent;
import game.engine.inventory.items.consumable.food.Utopiberry;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class OrderInteractionTest {

    private static Colonist colonist(String name, String profession, int friendliness) {
        return new Colonist(null, name, ProfessionRegistry.get(profession), 30, 1000, 1, 'F',
                new Personality(Map.of(PersonalityTraits.FRIENDLINESS, friendliness)));
    }

    /** Runs one order interaction to the end; true if it lasted all 5 ticks. */
    private static boolean runOnce(Colonist customer, Colonist barista, GameEventBus bus, Cafe cafe, long now) {
        OrderInteraction talk = new OrderInteraction(customer, barista, cafe, bus);
        assertTrue(talk.claim(now));
        int ticks = 0;
        while (!talk.tick()) ticks++;
        return ticks + 1 == 5;
    }

    @Test
    void neutralCustomersAlwaysFinishOrdering() {
        GameEventBus bus = new GameEventBus();
        Cafe cafe = new Cafe();
        Colonist customer = colonist("C", "Unemployed", 0);
        Colonist barista = colonist("B", "Barista", 0);
        int finished = 0;
        for (int i = 0; i < 1000; i++) if (runOnce(customer, barista, bus, cafe, i * 10L)) finished++;
        // d100 + 60 with no personality or relationship pull is never below 50
        assertEquals(1000, finished);
    }

    @Test
    void deeplyUnlikableCustomersCanBeCutShort() {
        GameEventBus bus = new GameEventBus();
        Cafe cafe = new Cafe();
        Colonist customer = colonist("C", "Unemployed", -100);
        Colonist barista = colonist("B", "Barista", 0);
        int finished = 0;
        for (int i = 0; i < 1000; i++) if (runOnce(customer, barista, bus, cafe, i * 10L)) finished++;
        assertTrue(finished < 1000, "a -100 friendliness customer should sometimes be cut short");
    }

    @Test
    void aFinishedOrderIsPlacedThroughTheEventBus() {
        GameEventBus bus = new GameEventBus();
        AtomicInteger placed = new AtomicInteger();
        bus.economy().subscribe(OrderPlacedEvent.class, e -> placed.incrementAndGet());
        Cafe cafe = new Cafe();
        cafe.getInv().add(new Utopiberry(), 10);
        Colonist customer = colonist("C", "Unemployed", 100);
        Colonist barista = colonist("B", "Barista", 0);

        OrderInteraction talk = new OrderInteraction(customer, barista, cafe, bus);
        assertTrue(talk.claim(0));
        while (!talk.tick()) { }
        assertEquals(1, placed.get());
        assertNotNull(talk.getOrder());
    }
}
