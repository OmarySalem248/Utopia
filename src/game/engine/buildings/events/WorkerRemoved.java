package game.engine.buildings.events;

import game.engine.colonist.Colonist;

/** {@code worker} no longer works here. */
public record WorkerRemoved(Colonist worker) implements BuildingEvent {}
