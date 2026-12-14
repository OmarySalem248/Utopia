package game.engine.event.events;

import game.engine.event.domain.MapEvent;
import game.engine.map.tiles.Tile;

import java.util.List;

public record TileGetNeighboursEvent(Tile origin, List<Tile> neighbours) implements MapEvent{}