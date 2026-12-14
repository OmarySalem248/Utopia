package game.engine.actions.colonistActions.genericMicroActions;

import game.engine.colonist.ActionManager;
import game.engine.event.events.ColonistMoveEvent;
import game.engine.event.GameEventBus;
import game.engine.map.GameMap;
import game.engine.map.MemoryMap;
import game.engine.map.tiles.Coords;
import game.engine.map.tiles.MemoryTile;
import game.engine.map.tiles.Tile;

public class MoveAction extends MicroAction {


    private final Coords destination;
    private GameEventBus eventBus;

    private MemoryMap memoryMap;

    /** Stop on any tile next to the destination instead of on it (for things you can't stand on, like trees). */
    private final boolean adjacent;

    public MoveAction(ActionManager colonist, Coords destination) {
        this(colonist, destination, false);
    }

    public MoveAction(ActionManager colonist, Coords destination, boolean adjacent) {
        super("Move",colonist);
        this.destination = destination;
        this.adjacent = adjacent;
        this.eventBus = colonistam.getEventBus();
        this.memoryMap = colonistam.getMemoryMap();

    }

    public Coords getDestination() { return destination; }

    private boolean arrived(Tile current) {
        if (!adjacent) return current.same(destination);
        return Math.max(Math.abs(current.col - destination.x()), Math.abs(current.row - destination.y())) <= 1;
    }

    @Override
    public boolean execute() {

        Tile current = colonistam.getCurrentTile();
        this.memoryMap = colonistam.getMemoryMap();
        if (current == null || destination == null) return false;
        if (arrived(current)) return true;

        // Shortest path round remembered obstacles (trees, rocks)
        MemoryTile next = null;
        Coords step = memoryMap.firstStep(current.getCoords(), destination, adjacent);
        if (step != null) {
            next = memoryMap.getTile(step.x(), step.y());
        } else {
            // No known path (destination still in fog): head straight for it, x first then y,
            // trying the other axis if the straight step is blocked
            int dx = Integer.signum(destination.x() - current.col);
            int dy = Integer.signum(destination.y() - current.row);
            MemoryTile byX = dx != 0 ? memoryMap.getTile(current.col + dx, current.row) : null;
            MemoryTile byY = dy != 0 ? memoryMap.getTile(current.col, current.row + dy) : null;
            if (byX != null && !byX.blocksMovement()) next = byX;
            else if (byY != null && !byY.blocksMovement()) next = byY;
        }

        if (next == null || next.blocksMovement()) return false;
        eventBus.movement().fire(new ColonistMoveEvent(colonistam.getAvatar(),next));
        colonist.modEnergy(-1);

        return false;
    }
}