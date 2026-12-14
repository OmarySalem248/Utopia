package game.engine.event.events;

import game.engine.environment.GrowingTree;
import game.engine.event.domain.EnvironmentEvent;
import game.engine.map.tiles.Coords;

/** The young tree at {@code coords} has finished growing: the map swaps it for a full-grown tree. */
public record TreeGrownEvent(Coords coords, GrowingTree sapling) implements EnvironmentEvent {}
