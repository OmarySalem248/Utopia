package game.engine.actions.colonistActions.genericMacroActions;

import game.engine.actions.colonistActions.genericMicroActions.CheckAction;
import game.engine.actions.colonistActions.genericMicroActions.CollectDeliveryAction;
import game.engine.actions.colonistActions.genericMicroActions.DepositDeliveryAction;
import game.engine.actions.colonistActions.genericMicroActions.MoveAction;
import game.engine.actions.queue.QueuedAction;
import game.engine.buildings.Building;
import game.engine.buildings.BuildingType;
import game.engine.colonist.ActionManager;


import game.engine.colonist.memory.search.ClassSearch;
import game.engine.colonist.memory.search.Search;
import game.engine.colonist.memory.search.SearchResult;
import game.engine.inventory.Delivery;
import game.engine.inventory.Inventory;
import game.engine.inventory.items.Item;
import game.engine.inventory.items.ItemStack;
import game.engine.map.MemoryMap;
import game.engine.map.tiles.BuildingSnapshot;
import game.engine.map.tiles.Coords;
import game.engine.map.tiles.MemoryTile;
import game.engine.map.tiles.Tile;
import game.engine.colonist.memory.FOVCalculator;

import java.util.*;

import static game.engine.actions.colonistActions.genericMacroActions.SearchStage.DELIVERING;
import static game.engine.buildings.BuildingType.STORAGE;


public class SearchAction extends MacroAction {

    private Delivery delivery;

    private final Search search;
    private Tile foundTile = null;
    private int tilesExplored = 0;
    private SearchStage stage = SearchStage.COLLECTING;


    private BuildingSnapshot target;
    private static final int MAX_TILES = 20 * 20 * 4;

    /** If true, stop once the goods are collected and leave delivering them to the caller. */
    private final boolean collectOnly;

    public SearchAction(ActionManager colonist, Search search) {
        this(colonist, search, false);
    }

    public SearchAction(ActionManager colonist, Search search, boolean collectOnly) {
        super("Search", colonist);
        this.search = search;
        this.collectOnly = collectOnly;
        this.delivery = new Delivery();
        carries(delivery);
    }

    /** The goods this search collected. */
    public Delivery getDelivery() { return delivery; }

    public Tile getFoundTile() { return foundTile; }
    public boolean wasSuccessful() { return foundTile != null; }
    public Search getSearch() { return search; }

    public void setStage(SearchStage stage){
        this.stage = stage;
    }

    @Override
    public void updateQueue() {
        switch (stage) {
            case COLLECTING:
                Tile current = colonistam.getCurrentTile();
                MemoryMap memoryMap = colonistam.getMemoryMap();
                updateTargetMemory(memoryMap);
                if (notAtTarget(current)) {

                    if (memoryMap.getSnaps().containsKey(STORAGE)) {
                        Collection<BuildingSnapshot> potentialStor = memoryMap.getSnaps().get(STORAGE).values();
                        if (!potentialStor.isEmpty()) {
                            for (BuildingSnapshot snap : potentialStor) {
                                if (target == null) {
                                    target = snap;
                                } else {
                                    if (snap.hasInventoryData()) {
                                        if (betterResources(snap.getInventory())) {
                                            target = snap;
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (target != null && !getMicroQueue().isQueued(MoveAction.class)) {
                        queueAction(new QueuedAction(new MoveAction(colonistam, target.coords()), 10, true, true));
                    } else if (target == null) {
                        MemoryTile next = colonistam.getMemory().wanderUnexplored((MemoryTile) memoryMap.getTileByCoords(current.getCoords()));
                        if (next != null && !getMicroQueue().isQueued(MoveAction.class)) {
                            queueAction(new QueuedAction(new MoveAction(colonistam, next.getCoords()), 30, false, true));
                            // Not found — count the tile toward giving up
                            tilesExplored++;
                        }
                    }
                } else {
                    if (current.same(target.coords())) {
                        if (current.hasBuilding()) {
                            if (current.getBuilding().getBType() == STORAGE) {
                                var inv = current.getBuilding().getInv();
                                // Single collection path: one handful per collect, never more than still needed.
                                if (getMicroQueue().isQueued(CollectDeliveryAction.class)) break;
                                int remaining = search.getQuantity() - collectedSoFar();
                                if (remaining > 0 && search.invMatches(inv)) {
                                    foundTile = current;
                                    queueAction(new QueuedAction(
                                            new CollectDeliveryAction(colonistam, delivery, inv, search, remaining), 30, true, false));
                                } else if (collectedSoFar() > 0) {
                                    // Got everything asked for, or all this storage had
                                    recordSuccess();
                                    if (collectOnly) setComplete(true);
                                    else setStage(DELIVERING);
                                } else {
                                    // Storage doesn't have it — give up instead of waiting here
                                    recordFailure();
                                    setComplete(true);
                                }

                            }
                        }
                    }
                }


                if (tilesExplored >= MAX_TILES) {
                    recordFailure();
                    setComplete(true);
                }
                break;
            case DELIVERING:
                if(delivery.isEmpty()){
                    setComplete(true);
                    return;
                }
                if (!colonistam.getCurrentTile().getCoords().equals(search.getDest()) ) {
                    if(!getMicroQueue().isQueued(MoveAction.class)) {
                        queueAction(new QueuedAction(new MoveAction(colonistam, search.getDest()), 30, false, true));
                    }
                }else{
                    Building build = colonistam.getCurrentTile().getBuilding();
                    if(build != null && !getMicroQueue().isQueued(DepositDeliveryAction.class)) {
                        queueAction(new QueuedAction(new DepositDeliveryAction(colonistam, delivery, build.getInv()),30,true,false));
                    }
                }


        }


    }






    /** Refresh the target snapshot from memory, or drop it if the colonist no longer remembers it. */
    private void updateTargetMemory(MemoryMap memoryMap) {
        if (target == null) return;
        var ofType = memoryMap.getSnaps().get(target.type());
        target = (ofType == null) ? null : ofType.get(target.ref());
    }

    /** Total items currently held in this search's delivery. */
    private int collectedSoFar() {
        int total = 0;
        for (ItemStack s : delivery.getItems()) total += s.getQuantity();
        return total;
    }

    private boolean notAtTarget(Tile current) {
        if(target == null){
            return true;
        }
        return !target.coords().equals(current.getCoords());

    }

    private boolean betterResources(Inventory inventory) {
        if(target == null){
            return true;
        }
        if(!target.hasInventoryData()){
            return true;
        }
        Inventory targetinv = target.getInventory();

        float currentsuit = search.getSuitability(targetinv);
        float newsuit = search.getSuitability(inventory);
        return newsuit > currentsuit;
    }

    private void recordSuccess() {
        long tick = colonistam.getTime().tick();
        if (search instanceof ClassSearch cs) {
            colonistam.getMemory().recordClassSearch(cs.getItemClass(), SearchResult.SUCCESS, tick, foundTile);
        } else if (search instanceof game.engine.colonist.memory.search.TypeSearch ts) {
            colonistam.getMemory().recordTypeSearch(ts.getType(), SearchResult.SUCCESS, tick, foundTile);
        }
    }

    private void recordFailure() {
        long tick = colonistam.getTime().tick();
        if (search instanceof ClassSearch cs) {
            colonistam.getMemory().recordClassSearch(cs.getItemClass(), SearchResult.FAILED, tick, null);
        } else if (search instanceof game.engine.colonist.memory.search.TypeSearch ts) {
            colonistam.getMemory().recordTypeSearch(ts.getType(), SearchResult.FAILED, tick, null);
        }
    }
}