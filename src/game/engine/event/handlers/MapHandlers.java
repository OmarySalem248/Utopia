package game.engine.event.handlers;

import game.engine.Game;
import game.engine.event.GameEventBus;
import game.engine.event.events.ColonistCastRayEvent;
import game.engine.event.events.TileGetNeighboursEvent;

/** Map bus: answers colonists' vision and neighbour questions from the real map. */
public class MapHandlers {
    public MapHandlers(Game game, GameEventBus bus) {
        bus.map().subscribe(ColonistCastRayEvent.class, ray ->
                game.getMap().colonistCastRay(ray.visible(), ray.origin(), ray.dx(), ray.dy(), ray.memoryMap()));
        bus.map().subscribe(TileGetNeighboursEvent.class, tilen ->
                game.getMap().popNeighbours(tilen.origin(), tilen.neighbours()));
    }
}
