package game.engine.colonist.drives;

import game.engine.actions.interactions.InteractAction;
import game.engine.actions.interactions.InteractionChooser;
import game.engine.actions.queue.QueuedAction;
import game.engine.buildings.Building;
import game.engine.colonist.ActionManager;
import game.engine.colonist.Colonist;
import game.engine.colonist.ColonistAvatar;
import game.engine.map.tiles.Tile;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Company: start an interaction with someone awake on the tiles around (same building, or both outdoors). What
 * kind is up to {@link InteractionChooser}; how often a pair talks is up to their Relationship's cooldown
 * (see {@link InteractAction#claim}).
 */
public final class SocialDrive implements Drive {

    @Override
    public boolean consider(TickContext ctx) {
        ActionManager am = ctx.am;
        Colonist me = ctx.colonist;
        if (me.isInteractingAt(ctx.tick)) return false;
        Building here = am.getCurrentTile() != null ? am.getCurrentTile().getBuilding() : null;
        // Anyone on the 3x3 tiles around us (from the observe pass), not just our own tile
        for (Tile tile : am.getNearbyTiles()) {
            // Walls between: only talk to someone in the same building, or both outdoors (null == null)
            if (tile == null || tile.getBuilding() != here) continue;
            for (ColonistAvatar other : tile.getColonists()) {
                if (other == am.getAvatar() || other.getStatus().getIsAsleep()) continue;
                Colonist them = other.getColonist();
                boolean coworkers = here != null && me.getAssignedBuilding() == here && them.getAssignedBuilding() == here;
                InteractAction chat = InteractionChooser.choose(
                        new InteractionChooser.Situation(me, them, coworkers, ThreadLocalRandom.current()));
                if (chat.claim(ctx.tick)) {
                    am.getQueue().add(new QueuedAction(chat, Priority.SOCIAL, true, true));
                    return false; // one conversation at a time
                }
                // Busy or on cooldown with this one: try the next person nearby
            }
        }
        return false;
    }
}
