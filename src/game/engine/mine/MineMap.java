package game.engine.mine;

import game.engine.colonist.memory.MineMemory;
import game.engine.event.events.MineDamageEvent;
import game.engine.inventory.items.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The invisible 3D map under the visible one: 35 x 25 x 50 (x, y, depth).
 * Made with the map, only used when miners go mining. Colonists reach it through
 * the mine bus (MineDamageEvent, MineObserveEvent), never directly.
 */
public class MineMap {

    public static final int WIDTH = 35;
    public static final int HEIGHT = 25;
    public static final int DEPTH = 50;

    private final MineBase[][][] grid = new MineBase[DEPTH][HEIGHT][WIDTH]; // [z][y][x]

    public MineMap(long seed) {
        MineTileGen gen = new MineTileGen(seed);
        for (int z = 0; z < DEPTH; z++)
            for (int y = 0; y < HEIGHT; y++)
                for (int x = 0; x < WIDTH; x++)
                    grid[z][y][x] = new MineTile(new MineCoords(x, y, z), gen.generate(x, y, z));
    }

    public static boolean inBounds(MineCoords c) {
        return c.x() >= 0 && c.x() < WIDTH && c.y() >= 0 && c.y() < HEIGHT && c.z() >= 0 && c.z() < DEPTH;
    }

    /** The tile at {@code c}, or null off the map. */
    public synchronized MineBase get(MineCoords c) {
        return inBounds(c) ? grid[c.z()][c.y()][c.x()] : null;
    }

    /**
     * A miner hits the tile (reached through a MineDamageEvent) and takes {@code take} of its items.
     * The hit that breaks it also takes whatever is left and leaves a cave tile behind.
     * Safe from parallel tick groups.
     */
    public void damage(MineDamageEvent hit) {
        MineDamageEvent.Result result = hit.result();
        if (!(get(hit.target()) instanceof MineTile tile)) {
            result.gone = true; // already mined out
            return;
        }
        MineTile.Outcome outcome = tile.damage(hit.damage());
        if (outcome == MineTile.Outcome.MISSED) {
            result.gone = true;
            return;
        }
        List<ItemStack> taken = new ArrayList<>(hit.take() > 0 ? tile.takeDrops(hit.take()) : List.of());
        if (outcome == MineTile.Outcome.HIT) {
            result.drops = taken;
            return;
        }

        result.broken = true;
        taken.addAll(tile.takeDrops());
        result.drops = taken;
        MineCoords c = tile.getCoords();
        synchronized (this) {
            if (grid[c.z()][c.y()][c.x()] == tile) grid[c.z()][c.y()][c.x()] = new CaveTile(c);
        }
    }

    /** A miner standing at {@code at} sees that tile and the six next to it. */
    public void observe(MineCoords at, MineMemory memory) {
        for (MineCoords c : at.neighbours()) see(c, memory);
        see(at, memory);
    }

    private void see(MineCoords c, MineMemory memory) {
        MineBase tile = get(c);
        if (tile != null && tile.isCave()) memory.noteCave(c);
    }

    /** How many tiles have been mined out (for display/tests). */
    public synchronized int caveCount() {
        int n = 0;
        for (MineBase[][] level : grid)
            for (MineBase[] row : level)
                for (MineBase t : row)
                    if (t.isCave()) n++;
        return n;
    }
}
