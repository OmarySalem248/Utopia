package game.engine.event;

import game.engine.Game;
import game.engine.event.handlers.EconomyHandlers;
import game.engine.event.handlers.EngineeringHandlers;
import game.engine.event.handlers.EnvironmentHandlers;
import game.engine.event.handlers.MapHandlers;
import game.engine.event.handlers.MineHandlers;
import game.engine.event.handlers.MovementHandlers;
import game.engine.event.handlers.PopulationHandlers;
import game.engine.event.handlers.TimeHandlers;

/** Installs the handlers that apply global events to the real world: one class per domain bus. */
public class EventManager {
    public EventManager(Game game, GameEventBus bus) {
        new MovementHandlers(game, bus);
        new MapHandlers(game, bus);
        new EnvironmentHandlers(game, bus);
        new MineHandlers(game, bus);
        new EngineeringHandlers(game, bus);
        new EconomyHandlers(game, bus);
        new TimeHandlers(game, bus);
        new PopulationHandlers(game, bus);
    }
}
