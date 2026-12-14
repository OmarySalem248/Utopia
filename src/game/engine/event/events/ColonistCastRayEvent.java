package game.engine.event.events;

import game.engine.event.domain.MapEvent;
import game.engine.map.MemoryMap;
import game.engine.map.tiles.Tile;

import java.util.List;

public record ColonistCastRayEvent(List<Tile> visible, Tile origin, int dx, int dy, MemoryMap memoryMap) implements MapEvent {
}
