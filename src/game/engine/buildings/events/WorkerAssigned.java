package game.engine.buildings.events;

import game.engine.colonist.Colonist;

/** {@code worker} now works here. */
public record WorkerAssigned(Colonist worker) implements BuildingEvent {}
