package game.engine.buildings.events;

import game.engine.colonist.Colonist;

/** {@code resident} now lives here. */
public record ResidentMovedIn(Colonist resident) implements BuildingEvent {}
