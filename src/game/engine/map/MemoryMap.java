package game.engine.map;

import game.engine.buildings.Building;
import game.engine.buildings.BuildingType;
import game.engine.colonist.mind.Ref;
import game.engine.environment.EnviroObject;
import game.engine.environment.EnviroType;
import game.engine.inventory.Inventory;
import game.engine.inventory.items.ItemStack;
import game.engine.map.tiles.*;

import java.util.*;
import java.util.function.Consumer;

/**
 * MemoryMap.java
 * Per-colonist view of the game world.
 * Starts minimal — only spawn tile known, all others FogTile.
 * Grows and updates as the colonist observes their environment via FOV events.
 * This is what ActionManager and all actions interact with — never GameMap directly.
 */
public class MemoryMap extends GameMap {


    /** Remembered buildings by type, then by {@link Ref} (searches by type look only here). */
    Map<BuildingType,Map<Ref,BuildingSnapshot>> snaps = new HashMap<>();
    /** The same snapshots by Ref alone, for looking one up without knowing its type. */
    private final Map<Ref, BuildingSnapshot> buildingsByRef = new HashMap<>();

    /** Told each building newly remembered (called inside observe: keep it cheap). */
    private volatile Consumer<BuildingSnapshot> onBuildingRemembered = null;

    public void setOnBuildingRemembered(Consumer<BuildingSnapshot> listener) { this.onBuildingRemembered = listener; }

    /** Nobody stands on remembered tiles: no reach to keep track of. */
    @Override
    protected void linkNeighbourhoods() {}

    public MemoryMap(Tile spawnTile) {
        // Start with minimum dimensions to contain the spawn tile
        super(spawnTile.col + 1, spawnTile.row + 1);

        // Fill everything with FogTile
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                grid[r][c] = new FogTile(c, r);
            }
        }

        // Spawn tile is known — replace with a basic known tile
        grid[spawnTile.row][spawnTile.col] = new MemoryTile(spawnTile, 0);
    }

    /**
     * Called when a real tile enters the colonist's FOV.
     * Upgrades FogTile → MemoryTile, or refreshes existing MemoryTile.
     * Expands grid dimensions if the observed tile is outside current bounds.
     */
    public synchronized void observe(Tile realTile, long tick) {
        ensureCapacity(realTile.col, realTile.row);

        Tile existing = grid[realTile.row][realTile.col];
        // Read what was remembered before overwriting it: 'existing' and 'updating' are the same
        // object for a known tile, so checking afterwards would always see the new snapshot
        BuildingSnapshot oldSnap = existing instanceof MemoryTile known ? known.getSnap() : null;
        if (existing instanceof MemoryTile mt) {
            mt.update(realTile, tick);
        } else {
            grid[realTile.row][realTile.col] = new MemoryTile(realTile, tick);
        }
        MemoryTile updating =  (MemoryTile) grid[realTile.row][realTile.col];
        Building b = realTile.getBuilding(); // read once: another thread can place one
        if (b != null) {
            if (oldSnap != null && oldSnap.id() == b.getId()) {
                updating.setSnap(oldSnap); // same building: keep its remembered inventory
            } else {
                BuildingSnapshot snapshot = new BuildingSnapshot(b.getName(), b.getBType(), b.getId(), b.getRealCoords(), tick);
                updating.setSnap(snapshot);
                if (oldSnap != null) removeSnap(oldSnap);
                logSnap(snapshot);
                Consumer<BuildingSnapshot> listener = onBuildingRemembered;
                if (listener != null) listener.accept(snapshot);
            }
        }
        else{
            updating.setSnap(null);
            if (oldSnap != null) removeSnap(oldSnap);
        }

        observeEnviro(updating, realTile, tick);
    }

    // -----------------------------------------------------------------------
    // Environmental objects (trees, ...) — remembered like buildings, keyed by type
    // -----------------------------------------------------------------------

    private final Map<EnviroType, Map<Ref, EnviroSnapshot>> enviroSnaps = new HashMap<>();
    /** The same snapshots by Ref alone. */
    private final Map<Ref, EnviroSnapshot> enviroByRef = new HashMap<>();

    /** Refresh what this tile holds. Only called when the tile is in view, so memory can go stale in between. */
    private void observeEnviro(MemoryTile memTile, Tile realTile, long tick) {
        EnviroObject obj = realTile.getEnviro(); // read once: it can be swapped by another thread
        EnviroSnapshot old = memTile.getEnviroSnap();
        if (obj != null) {
            EnviroSnapshot fresh = EnviroSnapshot.of(obj, realTile.getCoords(), tick);
            if (old != null && old.id() != fresh.id()) removeEnviroSnap(old);
            memTile.setEnviroSnap(fresh);
            enviroSnaps.computeIfAbsent(fresh.type(), k -> new HashMap<>()).put(fresh.ref(), fresh);
            enviroByRef.put(fresh.ref(), fresh);
        } else if (old != null) {
            removeEnviroSnap(old);
            memTile.setEnviroSnap(null);
        }
    }

    private void removeEnviroSnap(EnviroSnapshot snap) {
        Map<Ref, EnviroSnapshot> ofType = enviroSnaps.get(snap.type());
        if (ofType != null) ofType.remove(snap.ref());
        enviroByRef.remove(snap.ref(), snap);
    }

    /** All remembered objects of a type ("what trees do I remember?"). */
    public synchronized Collection<EnviroSnapshot> getEnviroSnaps(EnviroType type) {
        Map<Ref, EnviroSnapshot> ofType = enviroSnaps.get(type);
        return ofType == null ? List.of() : new ArrayList<>(ofType.values());
    }

    /** The remembered object with this Ref, or null if the colonist no longer remembers it as this type. */
    public synchronized EnviroSnapshot getEnviroSnap(EnviroType type, Ref ref) {
        Map<Ref, EnviroSnapshot> ofType = enviroSnaps.get(type);
        return ofType == null ? null : ofType.get(ref);
    }

    /** The remembered environment object with this Ref, whatever its type, or null. */
    public synchronized EnviroSnapshot getEnviroSnap(Ref ref) { return enviroByRef.get(ref); }

    /** Closest remembered object of this type within {@code maxDist} (Manhattan) of {@code from}, or null. */
    public synchronized EnviroSnapshot nearestEnviro(EnviroType type, Coords from, int maxDist) {
        Map<Ref, EnviroSnapshot> ofType = enviroSnaps.get(type);
        if (ofType == null) return null;
        EnviroSnapshot best = null;
        int bestDist = Integer.MAX_VALUE;
        for (EnviroSnapshot s : ofType.values()) {
            int d = manhattan(from, s.coords());
            if (d <= maxDist && d < bestDist) {
                best = s;
                bestDist = d;
            }
        }
        return best;
    }

    // -----------------------------------------------------------------------
    // Pathing over remembered tiles
    // -----------------------------------------------------------------------

    // x first, then y, so ties follow the old straight-line movement
    private static final int[][] STEPS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    /**
     * First step of the shortest known path from {@code from} to {@code to}, going round remembered
     * obstacles. With {@code adjacent}, any free tile next to {@code to} (diagonals count) is the goal —
     * used to walk up to something that blocks movement, like a tree.
     * @return coords of the next tile, or null if no path through known tiles exists
     */
    public synchronized Coords firstStep(Coords from, Coords to, boolean adjacent) {
        if (isGoal(from, to, adjacent)) return null;
        Map<Coords, Coords> cameFrom = new HashMap<>();
        ArrayDeque<Coords> queue = new ArrayDeque<>();
        cameFrom.put(from, from);
        queue.add(from);
        while (!queue.isEmpty()) {
            Coords cur = queue.poll();
            for (int[] s : STEPS) {
                Coords next = new Coords(cur.x() + s[0], cur.y() + s[1]);
                if (cameFrom.containsKey(next)) continue;
                MemoryTile t = getTile(next.x(), next.y());
                if (t == null || t.blocksMovement()) continue;
                cameFrom.put(next, cur);
                if (isGoal(next, to, adjacent)) {
                    // Walk back to the step right after 'from'
                    Coords step = next;
                    while (!cameFrom.get(step).equals(from)) step = cameFrom.get(step);
                    return step;
                }
                queue.add(next);
            }
        }
        return null;
    }

    private static boolean isGoal(Coords c, Coords to, boolean adjacent) {
        if (!adjacent) return c.equals(to);
        return Math.max(Math.abs(c.x() - to.x()), Math.abs(c.y() - to.y())) <= 1;
    }

    /**
     * Nearest reachable, unblocked known tile that borders unexplored ground, within {@code radius}
     * (Manhattan) of {@code origin}. Used for exploring. Tiles in {@code skip} are ignored.
     * @return its coords, or null if there's nothing left to explore in range
     */
    public synchronized Coords nearestFrontier(Coords from, Coords origin, int radius, Set<Coords> skip) {
        Set<Coords> seen = new HashSet<>();
        ArrayDeque<Coords> queue = new ArrayDeque<>();
        seen.add(from);
        queue.add(from);
        while (!queue.isEmpty()) {
            Coords cur = queue.poll();
            if (!cur.equals(from) && !skip.contains(cur) && manhattan(cur, origin) <= radius && bordersUnknown(cur)) {
                return cur;
            }
            for (int[] s : STEPS) {
                Coords next = new Coords(cur.x() + s[0], cur.y() + s[1]);
                if (!seen.add(next)) continue;
                MemoryTile t = getTile(next.x(), next.y());
                if (t == null || t.blocksMovement()) continue;
                queue.add(next);
            }
        }
        return null;
    }

    /** True if a neighbour is fog, or beyond what this memory map has grown to cover yet. */
    private boolean bordersUnknown(Coords c) {
        for (int[] s : STEPS) {
            int col = c.x() + s[0], row = c.y() + s[1];
            if (col < 0 || row < 0) continue; // real map edge
            if (col >= cols) { if (!eastEdgeKnown) return true; continue; }
            if (row >= rows) { if (!southEdgeKnown) return true; continue; }
            if (isFog(col, row)) return true;
        }
        return false;
    }

    // The memory grid only grows as far as the colonist has seen, so the far edges of the real map
    // look like unexplored ground until the colonist has stood next to them.
    private boolean eastEdgeKnown = false;
    private boolean southEdgeKnown = false;

    /**
     * Call after observing from {@code stoodAt}: neighbouring tiles are always observed, so if the grid
     * still ends right beside the colonist, that's the real edge of the map.
     */
    public synchronized void noteEdges(Coords stoodAt) {
        if (stoodAt.x() + 1 >= cols) eastEdgeKnown = true;
        if (stoodAt.y() + 1 >= rows) southEdgeKnown = true;
    }

    private static int manhattan(Coords a, Coords b) {
        return Math.abs(a.x() - b.x()) + Math.abs(a.y() - b.y());
    }

    public MemoryTile getTile(Coords c) {
        return getTile(c.x(), c.y());
    }

    public void logSnap(BuildingSnapshot snap) {
        snaps.computeIfAbsent(snap.type(), k -> new HashMap<>())
                .put(snap.ref(), snap);
        buildingsByRef.put(snap.ref(), snap);
    }

    public void removeSnap(BuildingSnapshot snap) {
        Map<Ref, BuildingSnapshot> typeMap = snaps.get(snap.type());
        if (typeMap != null) {
            typeMap.remove(snap.ref());
        }
        buildingsByRef.remove(snap.ref(), snap);
    }

    /** The remembered building with this Ref, whatever its type, or null. */
    public synchronized BuildingSnapshot getBuildingSnap(Ref ref) { return buildingsByRef.get(ref); }
    /**
     * Called when GameMap returns the 3x3 immediate surroundings.
     * These tiles are treated as freshly observed.
     */
    public synchronized void observeImmediate(Tile[] surroundings, long tick) {
        for (Tile t : surroundings) {
            if (t != null) observe(t, tick);
        }
    }

    /** Expand grid if observed tile is outside current dimensions. */
    private void ensureCapacity(int col, int row) {
        if (col < cols && row < rows) return;

        int newCols = Math.max(cols, col + 1);
        int newRows = Math.max(rows, row + 1);
        Tile[][] newGrid = new Tile[newRows][newCols];

        // Copy existing grid
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                newGrid[r][c] = grid[r][c];
            }
        }

        // Fill new cells with FogTile
        for (int r = 0; r < newRows; r++) {
            for (int c = 0; c < newCols; c++) {
                if (newGrid[r][c] == null) {
                    newGrid[r][c] = new FogTile(c, r);
                }
            }
        }

        this.grid = newGrid;
        this.cols = newCols;
        this.rows = newRows;
    }

    @Override
    public MemoryTile getTile(int col, int row){
        // Bounds first: indexing the grid with an out-of-range tile throws
        if (col < 0 || col >= cols || row < 0 || row >= rows) return null;
        Tile tile = grid[row][col];
        if ( tile instanceof FogTile) return null;

        if (tile == null) {
            return  null;
        }

        return (MemoryTile) tile;
    }

    @Override

    public Coords findBuildingCoordsByType(BuildingType type) {
        if (!snaps.containsKey(type)) return null;
        Map<Ref, BuildingSnapshot> typeMap = snaps.get(type);
        if (typeMap.isEmpty()) return null;
        return typeMap.values().stream()
                .max(Comparator.comparingLong(BuildingSnapshot::getFirstObservedTick))
                .map(BuildingSnapshot::coords)
                .orElse(null);
    }

    public boolean isFog(int col, int row) {
        Tile t = grid[row][col];
        return t == null || t instanceof FogTile;
    }

    /** Closest remembered building of any of these types (Manhattan from {@code from}), or null. */
    public synchronized BuildingSnapshot nearestBuilding(Set<BuildingType> types, Coords from) {
        BuildingSnapshot best = null;
        int bestDist = Integer.MAX_VALUE;
        for (BuildingType type : types) {
            Map<Ref, BuildingSnapshot> ofType = snaps.get(type);
            if (ofType == null) continue;
            for (BuildingSnapshot s : ofType.values()) {
                int d = manhattan(from, s.coords());
                if (d < bestDist) {
                    best = s;
                    bestDist = d;
                }
            }
        }
        return best;
    }

    public Map<BuildingType,Map<Ref, BuildingSnapshot>>  getSnaps() {
        return snaps;
    }
    @Override
    public void popNeighbours(Tile origin, List<Tile> neighbours) {
        neighbours = getNeighbours(origin);
    }
}