package game.engine.map;


import game.engine.buildings.workplaces.EngineeringHub;
import game.engine.buildings.workplaces.Exomarket;
import game.engine.buildings.workplaces.Farm;
import game.engine.buildings.workplaces.LumberMill;
import game.engine.buildings.workplaces.Mine;
import game.engine.buildings.misc.Storage;
import game.engine.buildings.*;
import game.engine.colonist.ColonistAvatar;
import game.engine.environment.*;
import game.engine.event.events.EnviroDamageEvent;
import java.util.concurrent.CopyOnWriteArrayList;

import game.engine.inventory.items.seed.UberrySeed;
import game.engine.inventory.items.consumable.food.UtopiaBar;
import game.engine.map.tiles.Coords;
import game.engine.map.tiles.MemoryTile;
import game.engine.map.tiles.Tile;
import game.engine.mine.MineMap;
import game.engine.time.GameTime;

import java.util.*;




public class GameMap {

    // -----------------------------------------------------------------------
    // Map data
    // -----------------------------------------------------------------------
    public int    cols;
    public int rows;
    private List<ColonistAvatar> avatars;

    private GameTime time;
    Tile[][] grid;   // grid[row][col]
    private ArrayList<Building> buildings;


    /** Create a blank map filled with PLAINS. */
    public GameMap(int cols, int rows) {
        this.buildings = new ArrayList<>();
        this.avatars = new ArrayList<>();
        this.cols = cols;
        this.rows = rows;
        this.grid = new Tile[rows][cols];
        this.time = new GameTime(0,0,0,0,0);
        popMap();
    }

    public void updateTime(GameTime time){
        this.time = time;
    }


    public void popMap(){
        for (int r = 0; r < rows; r++)
            for (int c = 0; c < cols; c++)
                grid[r][c] = new Tile(c, r);
        linkNeighbourhoods();
    }

    /** Create a map from an existing 2-D tile array [row][col]. */
    public GameMap(Tile[][] grid) {
        this.rows = grid.length;
        this.cols = grid[0].length;
        this.grid = grid;
        linkNeighbourhoods();
    }

    /**
     * Give every tile its 3x3 neighbourhood (fewer at the edges), for keeping track of who is in reach. A
     * {@code MemoryMap} skips it: nobody stands on remembered tiles.
     */
    protected void linkNeighbourhoods() {
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                List<Tile> around = new ArrayList<>(9);
                for (int dr = -1; dr <= 1; dr++) {
                    for (int dc = -1; dc <= 1; dc++) {
                        int rr = r + dr, cc = c + dc;
                        if (rr >= 0 && rr < rows && cc >= 0 && cc < cols) around.add(grid[rr][cc]);
                    }
                }
                grid[r][c].setNeighbourhood(around);
            }
        }
    }

    public static GameMap getBasicMap() {
        GameMap basicMap =  new GameMap(35,25);
        basicMap.placeBuilding(new Farm(),2,2);
        basicMap.placeBuilding(new LumberMill(),7,2);
        basicMap.placeBuilding(new Mine(),8,3);
        basicMap.placeBuilding(new EngineeringHub(),12,3);
        Storage beginnerSt = new Storage();
        beginnerSt.getInv().add(new UberrySeed(),10);
        beginnerSt.getInv().add(new UtopiaBar(),50);
        basicMap.placeBuilding(beginnerSt,1,7);
        basicMap.placeBuilding(new Exomarket(),4,9);
        basicMap.placeEnvironment();
        basicMap.mineMap = new MineMap(MINE_SEED);
        return basicMap;
    }

    // -----------------------------------------------------------------------
    // The mine (invisible 3D map under this one)
    // -----------------------------------------------------------------------

    private static final long MINE_SEED = 20261206L;
    private MineMap mineMap;

    /** The MineMap made with this map, or null if this map has none. */
    public MineMap getMineMap() { return mineMap; }

    // -----------------------------------------------------------------------
    // Environmental objects (trees, ...)
    // -----------------------------------------------------------------------

    private final List<EnviroObject> enviroObjects = new CopyOnWriteArrayList<>();

    /**
     * Puts the map's trees (and later rocks) down. Hard-coded for now:
     * world generation replaces this one method later.
     */
    public void placeEnvironment() {
        // A grove north-east of the workplaces, partly in view of the lumber mill
        int[][] oaks   = {{16, 6}, {17, 6}, {18, 7}, {16, 8}, {19, 5}};
        int[][] birches = {{17, 8}, {18, 5}, {20, 7}};
        // A bigger wood in the south-east, out of sight from the mill
        int[][] farOaks    = {{25, 16}, {27, 16}, {26, 18}, {28, 19}, {24, 20}};
        int[][] farBirches = {{26, 15}, {29, 17}, {25, 19}, {27, 21}};
        for (int[] p : oaks)       placeEnviro(new OakTree(),   p[0], p[1]);
        for (int[] p : birches)    placeEnviro(new BirchTree(), p[0], p[1]);
        for (int[] p : farOaks)    placeEnviro(new OakTree(),   p[0], p[1]);
        for (int[] p : farBirches) placeEnviro(new BirchTree(), p[0], p[1]);
    }

    /** Place an environmental object on an empty tile. Returns false if the tile is taken or off the map. */
    public boolean placeEnviro(EnviroObject obj, int col, int row) {
        Tile tile = getTile(col, row);
        if (tile == null || tile.hasBuilding() || tile.hasEnviro() || tile.getBuildProject() != null) return false;
        tile.placeEnviro(obj);
        enviroObjects.add(obj);
        return true;
    }

    public List<EnviroObject> getEnviroObjects() { return enviroObjects; }

    /**
     * A colonist chops the object on {@code coords} (reached through an EnviroDamageEvent on the environment bus).
     * Every chop that lands gives its yield. Safe to call from parallel tick groups: damage is
     * synchronized on the object, so exactly one chopper fells it and swaps in the regrowth stage.
     */
    public void damageEnviro(EnviroDamageEvent hit) {
        Tile tile = getTileFromCoords(hit.coords());
        EnviroObject obj = tile == null ? null : tile.getEnviro();
        EnviroDamageEvent.Result result = hit.result();
        if (!(obj instanceof Tree tree) || obj.getId() != hit.targetId()) {
            result.gone = true; // felled (or replaced) since the colonist last saw it
            return;
        }
        EnviroObject.HitOutcome outcome = tree.damage(hit.damage());
        if (outcome == EnviroObject.HitOutcome.MISSED) {
            result.gone = true;
            return;
        }
        result.yield = tree.getYield();
        if (outcome == EnviroObject.HitOutcome.HIT) return;

        result.felled = true;
        GrowingTree sapling = tree.createSapling();
        replaceEnviro(tile, tree, sapling);
        result.sapling = sapling;
    }

    /** A young tree finished growing: swap it for a full-grown tree of its class, if it's still there. */
    public void regrowTree(Coords coords, GrowingTree sapling) {
        Tile tile = getTileFromCoords(coords);
        if (tile != null) replaceEnviro(tile, sapling, sapling.grow());
    }

    /** Swap {@code old} for {@code replacement} on the tile, if it's still there. */
    private void replaceEnviro(Tile tile, EnviroObject old, EnviroObject replacement) {
        synchronized (tile) {
            if (tile.getEnviro() != old) return;
            tile.placeEnviro(replacement);
        }
        enviroObjects.remove(old);
        enviroObjects.add(replacement);
    }

    // -----------------------------------------------------------------------
    // Accessors
    // -----------------------------------------------------------------------

    /** Returns the tile at (col, row), or null if out of bounds. */
    public Tile getTile(int col, int row) {
        if (col < 0 || col >= cols || row < 0 || row >= rows) return null;
        return grid[row][col];
    }

    public void placeBuilding(Building building, int col, int row){
        this.buildings.add(building);

        getTile(col, row).placeBuilding(building);
    }

    public void addAvatar(ColonistAvatar avatar) {
        avatars.add(avatar);
        // Register on its starting tile, otherwise others can't see it there until it first moves
        if (avatar.getCurrentTile() != null && !avatar.getCurrentTile().getColonists().contains(avatar)) {
            avatar.getCurrentTile().colonistEnter(avatar);
        }
    }
    public void removeAvatar(ColonistAvatar avatar) { avatars.remove(avatar); }
    public List<ColonistAvatar> getAvatars()        { return avatars; }

    /** Returns true if (col, row) is within the map bounds. */
    public boolean inBounds(int col, int row) {
        return col >= 0 && col < cols && row >= 0 && row < rows;
    }
    public Tile findSpawn() {
        Queue<Tile> queue = new LinkedList<>();
        Set<Tile> visited = new HashSet<>();

        Tile start = getTile(18, 13);
        queue.add(start);
        visited.add(start);

        while (!queue.isEmpty()) {
            Tile current = queue.poll();
            if (current.isEmpty()) return current;
            for (Tile n : getNeighbours(current)) {
                if (visited.add(n)) queue.add(n);
            }
        }
        return null;
    }

    public List<Tile> getNeighbours(Tile tile) {
        List<Tile> neighbours = new ArrayList<>();
        int[][] offsets = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] offset : offsets) {
            Tile t = this.getTile(tile.col + offset[0], tile.row + offset[1]);
            if (t != null) neighbours.add(t);
        }
        return neighbours;
    }

    public ArrayList<Building> getBuildings() {
        return buildings;
    }


    public void moveAvatar(ColonistAvatar avatar, MemoryTile tile) {
        Tile realTile = locate(tile);
        // Memory can be stale (a tree grew back there): the real map has the final say
        if (realTile == null || realTile.blocksMovement()) return;
        avatar.getCurrentTile().colonistExit(avatar);
        realTile.colonistEnter(avatar);
        avatar.setCurrentTile(realTile);
    }

    public void colonistCastRay(List<Tile> visible, Tile origin, int dx, int dy,MemoryMap memoryMap) {

        List<Tile> ray = new ArrayList<>();

        int steps = Math.max(Math.abs(dx), Math.abs(dy));
        for (int i = 1; i <= steps; i++) {
            int col = origin.col + Math.round((float) dx * i / steps);
            int row = origin.row + Math.round((float) dy * i / steps);

            Tile tile = getTile(col, row);
            if (tile == null) break;
            memoryMap.observe(tile, time.tick());
            ray.add(tile);

            if (tile.blocksVision()) break; // include blocker but stop here
        }
        visible.addAll(ray);
    }
    public List<Tile> castRay(Tile origin, int dx, int dy) {
        List<Tile> ray = new ArrayList<>();

        int steps = Math.max(Math.abs(dx), Math.abs(dy));
        for (int i = 1; i <= steps; i++) {
            int col = origin.col + Math.round((float) dx * i / steps);
            int row = origin.row + Math.round((float) dy * i / steps);

            Tile tile = getTile(col, row);
            if (tile == null) break;

            ray.add(tile);

            if (tile.blocksVision()) break; // include blocker but stop here
        }

        return ray;
    }

    public Tile getTileFromCoords(Coords coords){
        return getTile(coords.x(), coords.y());
    }
    public Coords findBuildingCoordsByType(BuildingType type){
        for(Building building: buildings){
            if(building.getBType() == type){
                return building.getRealCoords();
            }
        }
        return null;
    }
    public Tile locate(MemoryTile memoryTile){
        return getTile(memoryTile.col,memoryTile.row);
    }

    public void popNeighbours(Tile origin, List<Tile> neighbours) {
        neighbours = getNeighbours(origin);
    }

    public Tile getTileByCoords(Coords coords) {
        return getTile(coords.x(),coords.y());
    }
}