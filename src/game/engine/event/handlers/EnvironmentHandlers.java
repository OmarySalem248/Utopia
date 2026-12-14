package game.engine.event.handlers;

import game.engine.Game;
import game.engine.event.GameEventBus;
import game.engine.environment.GrowingTree;
import game.engine.event.events.EnviroDamageEvent;
import game.engine.event.events.TreeGrownEvent;

/** Environment bus: damages trees and other map objects, and regrows felled trees. */
public class EnvironmentHandlers {
    public EnvironmentHandlers(Game game, GameEventBus bus) {
        bus.environment().subscribe(EnviroDamageEvent.class, hit -> {
            game.getMap().damageEnviro(hit);
            // Felled: the regrowth stage turns back into a tree after its tree class's growth time
            GrowingTree sapling = hit.result().sapling;
            if (sapling != null) {
                sapling.startGrowing(hit.coords(), bus.environment());
                game.getClock().schedule(sapling, sapling.getGrowthTicks());
            }
        });
        bus.environment().subscribe(TreeGrownEvent.class, grown ->
                game.getMap().regrowTree(grown.coords(), grown.sapling()));
    }
}
