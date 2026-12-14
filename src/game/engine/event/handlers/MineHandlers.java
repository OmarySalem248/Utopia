package game.engine.event.handlers;

import game.engine.Game;
import game.engine.event.GameEventBus;
import game.engine.event.events.MineDamageEvent;
import game.engine.event.events.MineObserveEvent;

/** Mine bus: applies miners' hits to the mine and shows them what's around. */
public class MineHandlers {
    public MineHandlers(Game game, GameEventBus bus) {
        bus.mine().subscribe(MineDamageEvent.class, hit -> {
            if (game.getMap().getMineMap() != null) game.getMap().getMineMap().damage(hit);
            else hit.result().gone = true;
        });
        bus.mine().subscribe(MineObserveEvent.class, look -> {
            if (game.getMap().getMineMap() != null) game.getMap().getMineMap().observe(look.at(), look.memory());
        });
    }
}
