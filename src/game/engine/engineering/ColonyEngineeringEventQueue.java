package game.engine.engineering;

import game.engine.buildings.workplaces.EngineeringHub;
import game.engine.map.tiles.Coords;

import java.util.ArrayList;
import java.util.List;

/**
 * The colony-wide queue that workshops' {@link EngineeringRequest}s arrive in (through the
 * {@code EngineeringRequest} on the engineering bus). Each request goes to the nearest Engineering Hub; with no hub
 * yet it waits here until one is added. Fed from the Swing thread, read by the clock: synchronized.
 */
public class ColonyEngineeringEventQueue {

    private final List<EngineeringHub> hubs = new ArrayList<>();
    private final List<EngineeringRequest> pending = new ArrayList<>();

    /** Routes {@code request} to the nearest hub, or keeps it until there is one. */
    public synchronized void submit(EngineeringRequest request) {
        Coords at = request.workshop().getRealCoords();
        EngineeringHub hub = at == null ? null : nearestHub(at);
        if (hub == null) pending.add(request);
        else hub.addWorkshopTask(request);
    }

    /** A hub joined the colony: it takes the requests that were waiting for one. */
    public synchronized void hubAdded(EngineeringHub hub) {
        if (hubs.contains(hub)) return;
        hubs.add(hub);
        List<EngineeringRequest> waiting = new ArrayList<>(pending);
        pending.clear();
        for (EngineeringRequest r : waiting) {
            if (r.order().isOpen()) submit(r);
        }
    }

    /** Requests still waiting for a hub. */
    public synchronized List<EngineeringRequest> getPending() {
        pending.removeIf(r -> !r.order().isOpen());
        return List.copyOf(pending);
    }

    private EngineeringHub nearestHub(Coords from) {
        EngineeringHub best = null;
        long bestDist = Long.MAX_VALUE;
        for (EngineeringHub hub : hubs) {
            Coords c = hub.getRealCoords();
            if (c == null) continue;
            long dx = c.x() - from.x(), dy = c.y() - from.y();
            long dist = dx * dx + dy * dy;
            if (dist < bestDist) {
                bestDist = dist;
                best = hub;
            }
        }
        return best;
    }
}
