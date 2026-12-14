package game.engine.buildings.events;

import game.engine.crafting.CraftOrder;

/** A workshop was given a new order. */
public record CraftOrderAdded(CraftOrder order) implements BuildingEvent {}
