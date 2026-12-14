package game.engine.event.handlers;

import game.engine.Game;
import game.engine.engineering.EngineeringRequest;
import game.engine.event.GameEventBus;
import game.engine.event.events.BuildingCompleteEvent;

/** Engineering bus: queues workshop requests for a hub and places finished buildings. */
public class EngineeringHandlers {
    public EngineeringHandlers(Game game, GameEventBus bus) {
        bus.engineering().subscribe(EngineeringRequest.class, req ->
                game.getColony().getEngineeringQueue().submit(req));
        bus.engineering().subscribe(BuildingCompleteEvent.class, done ->
                game.getColony().completeProject(done.project(), game.getMap()));
    }
}
