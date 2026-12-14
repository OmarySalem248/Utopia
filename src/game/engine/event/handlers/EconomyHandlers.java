package game.engine.event.handlers;

import game.engine.Game;
import game.engine.event.GameEventBus;
import game.engine.event.events.OrderPlacedEvent;
import game.engine.event.events.ResourceProducedEvent;
import game.engine.event.events.SaleEvent;

/** Economy bus: splits sales through the treasury, passes orders to restaurants, counts produced goods. */
public class EconomyHandlers {
    public EconomyHandlers(Game game, GameEventBus bus) {
        bus.economy().subscribe(SaleEvent.class, sale ->
                game.getColony().getTreasury().applySale(sale.total(), sale.split(), sale.seller(), sale.what()));
        bus.economy().subscribe(OrderPlacedEvent.class, placed ->
                placed.order().getRestaurant().placeOrder(placed.order()));
        bus.economy().subscribe(ResourceProducedEvent.class, rpe ->
                game.getColony().getResources().add(rpe.produced()));
    }
}
