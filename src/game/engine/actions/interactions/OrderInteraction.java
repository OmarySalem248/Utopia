package game.engine.actions.interactions;

import game.engine.buildings.Order;
import game.engine.buildings.Restaurant;
import game.engine.colonist.Colonist;
import game.engine.colonist.personality.PersonalityTraits;
import game.engine.event.GameEventBus;
import game.engine.event.events.OrderPlacedEvent;
import game.engine.inventory.items.Item;
import game.engine.inventory.items.consumable.food.Preparable;
import game.engine.relationships.RelationshipType;

/**
 * A customer (c1) ordering from a barista (c2). Takes 5 ticks; the roll to cut it short gets +60,
 * so only bad luck or a deeply unlikable customer ends it early. Completed, it places an order
 * through the event bus; cut short, there's no order. Either way they got to know each other a bit.
 */
public class OrderInteraction extends InteractAction {

    private final Restaurant restaurant;
    private final GameEventBus eventBus;
    private Order order; // set once the order is placed

    public OrderInteraction(Colonist customer, Colonist barista, Restaurant restaurant, GameEventBus eventBus) {
        super(customer, barista, 5);
        this.restaurant = restaurant;
        this.eventBus = eventBus;
    }

    /** The order this placed, or null (cut short, or nothing on the menu could be made). */
    public Order getOrder() { return order; }

    @Override public int baseCooldown()          { return 0; }    // order whenever hungry
    @Override protected int rollBonus()          { return 60; }
    @Override protected boolean needsBattery()   { return false; } // a service, not a chat
    @Override protected int batteryCostPerTick() { return 1; }
    @Override protected void onTick() {}

    @Override
    public String timelineText() {
        return order == null ? null : "ordered " + ((Item) order.getItem()).getName() + " from " + c2.getName();
    }

    @Override
    protected void onComplete() {
        // Small, and up to how friendly they both are: -5..+5
        int warmth = (c1.getPersonality().getTrait(PersonalityTraits.FRIENDLINESS)
                + c2.getPersonality().getTrait(PersonalityTraits.FRIENDLINESS)) / 40;
        rel1.adjustValue(RelationshipType.PROXIMITY, 1);
        rel2.adjustValue(RelationshipType.PROXIMITY, 1);
        rel1.adjustValue(RelationshipType.PLATONIC, warmth);
        rel2.adjustValue(RelationshipType.PLATONIC, warmth);

        if (ticksElapsed < duration) return; // cut short: no order
        Preparable item = restaurant.chooseFor(c1);
        if (item == null) return;
        order = new Order(restaurant, c1, c2, item);
        eventBus.economy().fire(new OrderPlacedEvent(order));
    }
}
