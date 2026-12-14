package game.engine.buildings.events;

import game.engine.colonist.Colonist;

/** {@code resident} no longer lives here. */
public record ResidentMovedOut(Colonist resident) implements BuildingEvent {}
