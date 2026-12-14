package game.engine.colonist;

import game.engine.map.tiles.Tile;
import game.engine.time.GameTime;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
/*
Physical representation of colonist, the shell that contains data in Colonist class and decision making in ActionManager
 */
public class ColonistAvatar {
    private final Colonist colonist;
    private Tile currentTile;
    private  ActionManager actionManager;

    private ColonistStatus status;

    // ----- Reach: who is within one tile, kept up to date by Tile.colonistEnter/Exit -----
    // Written from whichever thread moves (the mover's, or a neighbour's), so concurrent sets.
    private final Set<ColonistAvatar> reach = ConcurrentHashMap.newKeySet();
    /** Came into reach since the social drive last looked. */
    private final Set<ColonistAvatar> newcomers = ConcurrentHashMap.newKeySet();

    public ColonistAvatar(Colonist colonist, Tile startingTile) {
        this.colonist    = colonist;
        this.currentTile = startingTile;
        this.status = new ColonistStatus(this);
    }

    public void setActionManager(ActionManager actionManager) {
        this.actionManager = actionManager;
    }

    public ColonistStatus getStatus(){
        return status;
    }

    public Colonist getColonist() { return colonist; }
    public Tile getCurrentTile()  { return currentTile; }

    public ActionManager getActionManager() {
        return actionManager;
    }

    public void tick(GameTime time) {
        actionManager.run(time,getCurrentTile());
        status.update(time);


    }
    public void setCurrentTile(Tile tile){

        this.currentTile = tile;
    }

    /** Called by {@link Tile} when {@code other} steps within one tile of us (or we of them). */
    public void cameIntoReach(ColonistAvatar other) {
        if (reach.add(other)) newcomers.add(other);
    }

    /** Called by {@link Tile} when {@code other} steps out of reach (or we do). */
    public void wentOutOfReach(ColonistAvatar other) {
        reach.remove(other);
        newcomers.remove(other);
    }

    /**
     * Everyone within one tile of us, any building, awake or not (callers filter). Checked against where both
     * stand, which drops anyone a move on another thread left behind by mistake.
     */
    public List<ColonistAvatar> inReach() {
        List<ColonistAvatar> out = new ArrayList<>(reach.size());
        for (ColonistAvatar other : reach) {
            if (near(other)) out.add(other);
            else wentOutOfReach(other);
        }
        return out;
    }

    /** Who came into reach since the last call (and is still here), and forget them as newcomers. */
    public List<ColonistAvatar> takeNewcomers() {
        if (newcomers.isEmpty()) return List.of();
        List<ColonistAvatar> out = new ArrayList<>(newcomers.size());
        for (ColonistAvatar other : newcomers) {
            newcomers.remove(other);
            if (reach.contains(other) && near(other)) out.add(other);
        }
        return out;
    }

    /** Forget who is new: they're all about to be looked at anyway. */
    public void clearNewcomers() { newcomers.clear(); }

    private boolean near(ColonistAvatar other) {
        Tile a = currentTile, b = other.currentTile;
        return a != null && b != null && Math.abs(a.col - b.col) <= 1 && Math.abs(a.row - b.row) <= 1;
    }


}
