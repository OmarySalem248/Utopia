package game.engine.event.handlers;

import game.engine.Game;
import game.engine.event.GameEventBus;
import game.engine.event.events.UtopianReady;

/** Population bus: brings grown Utopians out of the Utopilab. */
public class PopulationHandlers {
    public PopulationHandlers(Game game, GameEventBus bus) {
        bus.population().subscribe(UtopianReady.class, ready -> {
            if (game.spawnUtopian(ready)) ready.tube().clear(); // else the tube holds them and asks again
        });
    }
}
