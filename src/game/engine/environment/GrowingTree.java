package game.engine.environment;

import game.engine.event.EventBus;
import game.engine.event.domain.EnvironmentEvent;
import game.engine.event.events.TreeGrownEvent;
import game.engine.map.tiles.Coords;
import game.engine.inventory.items.ItemStack;
import game.engine.time.GameTime;
import game.engine.time.Tickable;

import java.util.List;

/**
 * Regrowth stage left where a tree was felled. Not cuttable, but still blocks movement and view.
 * Scheduled on the clock for its tree class's growth time; when that fires it fires a
 * {@link TreeGrownEvent} on the environment bus, and the map swaps it back for a full-grown tree of
 * the same class.
 */
public class GrowingTree extends EnviroObject implements Tickable {

    private final Tree felled;
    private Coords coords;
    private EventBus<EnvironmentEvent> bus;

    public GrowingTree(Tree felled) {
        super("Young " + felled.getName(), EnviroType.GROWING_TREE, 1);
        this.felled = felled;
    }

    /** Where it grows and the bus to announce it on; set when it's scheduled on the clock. */
    public void startGrowing(Coords coords, EventBus<EnvironmentEvent> bus) {
        this.coords = coords;
        this.bus = bus;
    }

    public long getGrowthTicks() { return felled.getGrowthTicks(); }

    /** A new full-grown tree of the class that was felled here. */
    public Tree grow() { return felled.regrow(); }

    /** Clock callback, runs once after the growth time. */
    @Override
    public long tick(GameTime time) {
        if (bus != null) bus.fire(new TreeGrownEvent(coords, this));
        return -1; // one-shot
    }

    @Override
    public List<ItemStack> getYield() { return List.of(); }
}
