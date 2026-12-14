package game.engine.event.handlers;

import game.engine.Game;
import game.engine.event.GameEventBus;
import game.engine.event.events.ColonistMoveEvent;

/** Movement bus: moves colonists' avatars on the real map. */
public class MovementHandlers {
    public MovementHandlers(Game game, GameEventBus bus) {
        bus.movement().subscribe(ColonistMoveEvent.class, mov -> game.getMap().moveAvatar(mov.avatar(), mov.to()));
    }
}
