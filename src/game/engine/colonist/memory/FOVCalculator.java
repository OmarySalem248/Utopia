package game.engine.colonist.memory;



import game.engine.event.events.ColonistCastRayEvent;
import game.engine.event.GameEventBus;
import game.engine.map.MemoryMap;
import game.engine.map.tiles.Tile;

import java.util.ArrayList;
import java.util.List;

public class FOVCalculator {

    /**
     * Returns all tiles visible from origin within radius.
     * Uses ray casting — stops ray when it hits a vision blocker.
     */
    public static List<Tile> calculate(Tile origin, int radius, GameEventBus eventBus,MemoryMap memMap) {
        List<Tile> visible = new ArrayList<>();
        visible.add(origin);

        // Cast rays to every tile on the perimeter of the radius
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                if (dx == 0 && dy == 0) continue;
                if (dx * dx + dy * dy > radius * radius) continue; // circular FOV


                eventBus.map().fire(new ColonistCastRayEvent(visible,origin,dx,dy, memMap));

            }
        }

        return visible;
    }

    /**
     * Casts a ray from origin toward (dx, dy).
     * Stops when it hits a vision blocker — includes the blocking tile but not beyond.
     */

}