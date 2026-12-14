package game.engine.event.events;

import game.engine.event.domain.EnvironmentEvent;
import game.engine.environment.GrowingTree;
import game.engine.inventory.items.ItemStack;
import game.engine.map.tiles.Coords;

import java.util.List;

/**
 * A colonist hits the environmental object they remember as {@code targetId} on {@code coords}.
 * The map fills in {@code result}, the same way TileGetNeighboursEvent fills its list.
 */
public record EnviroDamageEvent(Coords coords, int targetId, int damage, Result result) implements EnvironmentEvent {

    public EnviroDamageEvent(Coords coords, int targetId, int damage) {
        this(coords, targetId, damage, new Result());
    }

    public static class Result {
        /** The object isn't there any more (felled or replaced since the colonist last saw it). */
        public boolean gone = false;
        /** This hit felled it. True for exactly one hitter. */
        public boolean felled = false;
        /** What this chop gave (empty if it didn't land). */
        public List<ItemStack> yield = List.of();
        /** Regrowth stage left behind, for the clock to schedule. */
        public GrowingTree sapling = null;
    }
}
