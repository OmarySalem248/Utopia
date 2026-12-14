package game.engine.actions.colonistActions.genericMacroActions;

import game.engine.actions.colonistActions.genericMicroActions.MoveAction;
import game.engine.actions.queue.QueuedAction;
import game.engine.colonist.ActionManager;
import game.engine.event.timeline.Category;
import game.engine.event.timeline.Importance;
import game.engine.map.tiles.BuildingSnapshot;
import game.engine.colonist.ColonistAvatar;
import game.engine.map.tiles.Tile;
import game.engine.buildings.Building;
import game.engine.colonist.topics.experience.VenueExperience;

/**
 * Off-duty time at a remembered recreation building (Park, Cafe): walk there, then stay.
 * Utopians gathered on the same tile meet and chat through the usual social check.
 * Never finishes by itself: the ActionManager ends it when the Utopian gets tired or work is due.
 */
public class RecreationAction extends MacroAction {

    @Override
    public Category timelineCategory() { return Category.SOCIAL; }

    private final BuildingSnapshot venue;

    public RecreationAction(ActionManager colonist, BuildingSnapshot venue) {
        super("Heading out to relax", colonist);
        this.venue = venue;
    }

    @Override
    public void updateQueue() {
        if (!colonistam.getCurrentTile().same(venue.coords())) {
            if (!getMicroQueue().isQueued(MoveAction.class)) {
                queueAction(new QueuedAction(new MoveAction(colonistam, venue.coords()), 30, false, true));
            }
            return;
        }
        if (!arrived) {
            record(Importance.PERSONAL, "went to " + venue.getName() + " to relax");
            // Going there is doing something: a topic on this specific venue
            colonistam.experience(new VenueExperience.Arrived(venue));
        }
        arrived = true;
        setName("Relaxing");
        crowdSum += othersAround();
        crowdTicks++;
    }

    /** Leaving: how the visit went (how busy it was, against how busy they like it) shapes their opinion. */
    @Override
    public void setComplete(boolean complete) {
        if (complete && !getComplete() && crowdTicks > 0) {
            colonistam.experience(new VenueExperience.Visited(venue, (double) crowdSum / crowdTicks));
        }
        super.setComplete(complete);
    }

    /** Other awake Utopians on the tiles around us, in the venue (what the social check sees). */
    private int othersAround() {
        Building here = colonistam.getCurrentTile().getBuilding();
        int n = 0;
        for (Tile tile : colonistam.getNearbyTiles()) {
            if (tile == null || tile.getBuilding() != here) continue;
            for (ColonistAvatar other : tile.getColonists()) {
                if (other != colonistam.getAvatar() && !other.getStatus().getIsAsleep()) n++;
            }
        }
        return n;
    }

    private boolean arrived = false;
    private long crowdSum = 0;
    private int crowdTicks = 0;
}
