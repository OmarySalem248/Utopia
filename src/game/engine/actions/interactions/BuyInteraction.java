package game.engine.actions.interactions;

import game.engine.colonist.topics.Subject;
import game.engine.colonist.topics.Topic;
import game.engine.buildings.workplaces.InternalMarket;
import game.engine.colonist.Colonist;
import game.engine.colonist.personality.PersonalityTraits;
import game.engine.event.GameEvent;
import game.engine.event.GameEventBus;
import game.engine.event.GameEventType;
import game.engine.event.events.SaleEvent;
import game.engine.inventory.items.Item;
import game.engine.relationships.RelationshipType;

/**
 * A Utopian (c1) buying one item from a trader (c2) at an Internal Market. Takes 5 ticks, like
 * ordering at a cafe. Completed, the customer pays from their wallet and gets the item, and the
 * sale goes through the SALE event with the trader as seller; cut short, nothing changes hands.
 */
public class BuyInteraction extends InteractAction {

    private final InternalMarket market;
    private final Class<? extends Item> itemClass;
    private final GameEventBus eventBus;
    private Item bought; // set once paid for

    public BuyInteraction(Colonist customer, Colonist trader, InternalMarket market,
                          Class<? extends Item> itemClass, GameEventBus eventBus) {
        super(customer, trader, 5);
        this.market = market;
        this.itemClass = itemClass;
        this.eventBus = eventBus;
    }

    /** What they bought, or null (cut short, sold out or couldn't afford it). */
    public Item getBought() { return bought; }

    @Override public int baseCooldown()          { return 0; }
    @Override protected int rollBonus()          { return 60; }
    @Override protected boolean needsBattery()   { return false; } // a service, not a chat
    @Override protected int batteryCostPerTick() { return 1; }
    @Override protected void onTick() {}

    @Override
    public String timelineText() {
        return bought == null ? null : "bought a " + bought.getName() + " from " + c2.getName();
    }

    @Override
    protected void onComplete() {
        int warmth = (c1.getPersonality().getTrait(PersonalityTraits.FRIENDLINESS)
                + c2.getPersonality().getTrait(PersonalityTraits.FRIENDLINESS)) / 40;
        rel1.adjustValue(RelationshipType.PROXIMITY, 1);
        rel2.adjustValue(RelationshipType.PROXIMITY, 1);
        rel1.adjustValue(RelationshipType.PLATONIC, warmth);
        rel2.adjustValue(RelationshipType.PLATONIC, warmth);

        if (ticksElapsed < duration) return; // cut short: no sale
        int price = market.buyerPrice(itemClass);
        bought = market.buy(c1, itemClass);
        if (bought == null) return;
        // Buying something is doing something: a topic on what they bought
        c1.getTopics().experience(Subject.of(bought), Topic.Source.DID, currentTick());
        eventBus.fire(new GameEvent<>(GameEventType.SALE, new SaleEvent(
                price, market.getSplit(), c2, bought.getName() + " at the " + market.getType())));
    }
}
