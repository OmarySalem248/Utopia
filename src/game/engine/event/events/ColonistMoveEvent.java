package game.engine.event.events;

import game.engine.event.domain.MovementEvent;
import game.engine.colonist.ColonistAvatar;
import game.engine.map.tiles.MemoryTile;

public record ColonistMoveEvent(ColonistAvatar avatar, MemoryTile to) implements MovementEvent {
}
