package game.engine.actions.colonistActions.workAction.mining;

import game.engine.actions.colonistActions.genericMacroActions.DropOffAction;
import game.engine.actions.colonistActions.genericMacroActions.StoreAction;
import game.engine.actions.colonistActions.genericMicroActions.DepositDeliveryAction;
import game.engine.actions.colonistActions.genericMicroActions.MoveAction;
import game.engine.actions.colonistActions.workAction.mining.mineMicros.MineAction;
import game.engine.actions.colonistActions.workAction.mining.mineMicros.MineMoveAction;
import game.engine.actions.colonistActions.workAction.WorkAction;
import game.engine.actions.queue.QueuedAction;
import game.engine.buildings.Building;
import game.engine.colonist.ActionManager;
import game.engine.colonist.memory.MineMemory;
import game.engine.colonist.memory.ToDo;
import game.engine.colonist.memory.TodoType;
import game.engine.event.events.MineObserveEvent;
import game.engine.inventory.Delivery;
import game.engine.inventory.Inventory;
import game.engine.inventory.items.ItemStack;
import game.engine.inventory.items.ItemType;
import game.engine.map.tiles.Coords;
import game.engine.mine.MineCoords;
import game.engine.mine.MineMap;
import game.engine.time.GameTime;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Miner's work:
 * 1. go to the mine (the work building);
 * 2. enter the MineMap at (mineX, mineY, 0);
 * 3. pick a tile: follow the path of previous mining until a dead end, then pick at random.
 *    A miner with no mining of their own follows the caves other miners have dug;
 * 4. walk there through the cave tiles already mined out;
 * 5. mine it (MineAction, one hit a tick): every hit puts some of the tile's items in the miner's inventory;
 * 6. with a full load (or the tile mined out), carry the goods out and drop them off in the mine; when the mine is half full, take its
 *    goods on to storage (StoreAction). At the end of the shift, anything carried goes to storage.
 */
public class MiningAction extends WorkAction {

    /** The mine's goods move on to storage once it's this full. */
    private static final float STORE_RATIO = 0.5f;
    private static final int STORAGE_FULL_RETRY_TICKS = 120;
    /** Goods are carried out once the miner holds more than this many items (as woodcutters do with wood). */
    private static final int LOAD_SIZE = 25;
    private static final int IDLE_CHECK_TICKS = 240;

    private static final Random RANDOM = new Random();

    /** Stone, ore and gems in hand: filled when a tile breaks, emptied at the mine. */
    private final Delivery goods = new Delivery();

    private MineCoords target = null;
    private StoreAction lastStore = null;
    private DropOffAction lastDropOff = null;
    private int storeRetryTick = Integer.MIN_VALUE;
    private int dropOffRetryTick = Integer.MIN_VALUE;

    public MiningAction(ActionManager colonist) {
        super("Mining", colonist);
        carries(goods);
    }

    private Building mine() {
        return colonist.getAssignedBuilding();
    }

    private MineMemory memory() {
        return colonistam.getMemory().getMineMemory();
    }

    @Override
    public void updateQueue() {
        Building mine = mine();
        if (mine == null) return;
        MineMemory mem = memory();

        // Underground, look around every tick: cave tiles seen are remembered
        if (mem.isInMine()) {
            colonistam.getEventBus().mine().fire(new MineObserveEvent(mem.getPosition(), mem));
        }

        // Let running steps finish before deciding anything new
        if (getMicroQueue().isQueued(MineMoveAction.class)
                || getMicroQueue().isQueued(MineAction.class)
                || getMicroQueue().isQueued(MoveAction.class)
                || getMicroQueue().isQueued(DepositDeliveryAction.class)
                || getMicroQueue().isQueued(StoreAction.class)
                || getMicroQueue().isQueued(DropOffAction.class)) {
            return;
        }
        if (lastDropOff != null) {
            if (lastDropOff.hasLeftovers()) dropOffRetryTick = now() + STORAGE_FULL_RETRY_TICKS;
            lastDropOff = null;
        }

        boolean working = colonistam.status().getshouldWork();
        Coords mineCoords = mine.getRealCoords();
        boolean atMine = colonistam.getCurrentTile().same(mineCoords);

        // 6. Carrying a full load, or the tile being worked is mined out with goods in hand,
        //    or the shift is over: walk out of the mine (then come back to the same tile)
        boolean tileDone = target == null || mem.isWalkable(target);
        boolean loaded = goods.count() > LOAD_SIZE || (!goods.isEmpty() && tileDone);
        if (mem.isInMine() && (loaded || !working)) {
            if (mem.atEntrance()) {
                mem.leave();
            } else {
                setName(goods.isEmpty() ? "Leaving the mine" : "Carrying goods out of the mine");
                queueAction(new QueuedAction(new MineMoveAction(colonistam, mem.getEntrance(), false), 10, true, false));
                return;
            }
        }

        // 6. Out of the mine with goods: into the mine's store, or to storage at the end of the shift
        if (!goods.isEmpty() && !mem.isInMine()) {
            if (!working) {
                if (now() >= dropOffRetryTick) {
                    setName("Dropping off at storage");
                    lastDropOff = new DropOffAction(colonistam, goods, mine);
                    queueAction(new QueuedAction(lastDropOff, 100, true, true));
                }
            } else if (!atMine) {
                moveTo(mineCoords);
            } else if (canAcceptAny(mine.getInv())) {
                setName("Dropping off in the mine");
                queueAction(new QueuedAction(new DepositDeliveryAction(colonistam, goods, mine.getInv()), 30, true, false));
            } else {
                queueStore(mine); // mine full: clear some to storage, then drop off
            }
            return;
        }
        if (!working) return; // nothing in hand: the shift can end

        // 1. Go to the mine
        if (!mem.isInMine()) {
            if (!atMine) {
                setName("Going to the mine");
                moveTo(mineCoords);
                return;
            }
            // Mine half full: its goods go on to storage first
            if (isAtLeast(mine.getInv(), STORE_RATIO) && queueStore(mine)) {
                setName("Taking goods to storage");
                return;
            }
            // 2. Enter the MineMap at (mineX, mineY, 0)
            mem.enter(mineCoords.x(), mineCoords.y());
            colonistam.getEventBus().mine().fire(new MineObserveEvent(mem.getPosition(), mem));
        }

        // 3. Pick the tile to mine (again each time: what the miner has seen may change the answer)
        target = chooseTarget(mem);
        if (target == null) return; // nothing left to mine

        // 4. Walk there through the caves
        if (!mem.getPosition().isNextTo(target)) {
            if (mem.firstStep(mem.getPosition(), target, true) == null) {
                target = null; // no known way there: pick again
                return;
            }
            setName("Walking through the mine");
            queueAction(new QueuedAction(new MineMoveAction(colonistam, target, true), 10, true, false));
            return;
        }

        // 5. Mine it
        setName("Mining (level " + (target.z() + 1) + ")");
        queueAction(new QueuedAction(new MineAction(colonistam, target, goods), 50, true, false));
    }

    /** Tile picked at random at a dead end: kept until it's mined out, so the miner doesn't flip-flop. */
    private MineCoords randomPick = null;

    /**
     * Follow the path of previous mining (straight on from the last tile mined, through any caves
     * already dug along it) until it runs into the edge of the mine; then pick at random.
     * A miner with no mining of their own follows the caves other miners have dug, starting down
     * the shaft from the entrance and turning where the caves turn, and mines on from the end.
     * Miners forced down the same route therefore end up on the same tiles.
     */
    private MineCoords chooseTarget(MineMemory mem) {
        boolean ownPath = mem.getLastMined() != null && mem.getDirection() != null;
        MineCoords cur = ownPath ? mem.getLastMined() : mem.getEntrance();
        MineCoords dir = ownPath ? mem.getDirection() : MineCoords.DOWN;

        Set<MineCoords> visited = new HashSet<>();
        visited.add(cur);
        while (true) {
            MineCoords next = cur.plus(dir);
            if (MineMap.inBounds(next) && mem.isWalkable(next) && visited.add(next)) {
                cur = next; // already dug: keep going
                continue;
            }
            if (MineMap.inBounds(next) && !mem.isWalkable(next) && ownPath) {
                break; // solid straight ahead on their own path: mine it
            }
            // Following others' caves: turn where the caves turn (down first)
            MineCoords turn = ownPath ? null : caveTurn(mem, cur, visited);
            if (turn == null) break;
            dir = turn.minus(cur);
            cur = turn;
        }
        MineCoords next = cur.plus(dir);
        if (MineMap.inBounds(next) && !mem.isWalkable(next)) {
            randomPick = null;
            return next;
        }

        // Dead end: mine at random, next to the end of the path if possible
        if (randomPick != null && !mem.isWalkable(randomPick)) return randomPick;
        List<MineCoords> options = mem.solidNeighbours(cur);
        if (options.isEmpty()) options = mem.frontier();
        if (options.isEmpty()) return null;
        randomPick = options.get(RANDOM.nextInt(options.size()));
        return randomPick;
    }

    /** A remembered cave next to {@code at} not yet followed, preferring the one below. */
    private static MineCoords caveTurn(MineMemory mem, MineCoords at, Set<MineCoords> visited) {
        MineCoords down = at.plus(MineCoords.DOWN);
        if (MineMap.inBounds(down) && mem.isWalkable(down) && visited.add(down)) return down;
        for (MineCoords n : at.neighbours()) {
            if (n.z() >= 0 && mem.isWalkable(n) && visited.add(n)) return n;
        }
        return null;
    }

    private void moveTo(Coords dest) {
        queueAction(new QueuedAction(new MoveAction(colonistam, dest), 10, true, true));
    }

    /**
     * Queue a store trip unless the last one found storage full recently.
     * @return true if a trip was queued
     */
    private boolean queueStore(Building mine) {
        if (!colonistam.status().getshouldWork()) return false;
        int now = now();
        if (lastStore != null && lastStore.getComplete()) {
            if (lastStore.wasStorageFull()) storeRetryTick = now + STORAGE_FULL_RETRY_TICKS;
            lastStore = null;
        }
        if (now < storeRetryTick) return false;
        ItemType type = heaviestType(mine.getInv());
        if (type == null) return false;
        lastStore = new StoreAction(colonistam, mine.getPreferredStorage(), mine, type);
        queueAction(new QueuedAction(lastStore, 100, true, true));
        return true;
    }

    /** Mine goods come in three types (stone, ore, gems); a store trip takes the one using the most room. */
    private static final ItemType[] MINE_TYPES = { ItemType.RESOURCE, ItemType.ORE, ItemType.GEM };

    private static ItemType heaviestType(Inventory inv) {
        ItemType best = null;
        float bestWeight = 0;
        for (ItemType t : MINE_TYPES) {
            float w = 0;
            for (ItemStack s : inv.getByType(t)) w += s.getTotalWeight();
            if (w > bestWeight) { bestWeight = w; best = t; }
        }
        return best;
    }

    private boolean canAcceptAny(Inventory inv) {
        for (ItemStack s : goods.getItems()) {
            if (!s.isEmpty() && inv.canFit(s.getItem()) > 0) return true;
        }
        return false;
    }

    private static boolean isAtLeast(Inventory inv, float ratio) {
        float max = inv.getMaxWeight();
        return max > 0 && inv.getCurrentWeight() / max >= ratio;
    }

    private int now() {
        return colonistam.getTime() != null ? colonistam.getTime().tick() : 0;
    }

    // -------------------------------------------------------------------------
    // WorkAction hooks
    // -------------------------------------------------------------------------

    /** Not while carrying goods, still in the mine, or mid store/drop-off trip. */
    @Override
    public boolean canStopNow() {
        return goods.isEmpty()
                && !memory().isInMine()
                && !getMicroQueue().isQueued(StoreAction.class)
                && !getMicroQueue().isQueued(DropOffAction.class)
                && !getMicroQueue().isQueued(DepositDeliveryAction.class);
    }

    /** Leave early only if there's nothing left anywhere to mine. */
    @Override
    public boolean hasNothingLeftToDo() {
        Building mine = mine();
        if (mine == null) return true;
        if (!colonistam.getCurrentTile().same(mine.getRealCoords())) return false;
        if (!goods.isEmpty() || memory().isInMine() || !getMicroQueue().isEmpty()) return false;
        if (isAtLeast(mine.getInv(), STORE_RATIO) && now() >= storeRetryTick) return false;
        MineMemory mem = memory();
        if (mem.getEntrance() == null) return false; // never been in: go and look
        return chooseTarget(mem) == null;
    }

    @Override
    public boolean setReminder(Building building) {
        if (building == null) {
            setComplete(true);
            return false;
        }
        GameTime todoTime = colonistam.getMemory().setTime(colonistam.getTime(), IDLE_CHECK_TICKS);
        colonistam.getMemory().addToDo(new ToDo(building.getCoords().get(0), todoTime, TodoType.WORK));
        setComplete(true);
        return true;
    }
}
