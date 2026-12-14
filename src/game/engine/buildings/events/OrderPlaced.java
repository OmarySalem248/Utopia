package game.engine.buildings.events;

import game.engine.buildings.Order;

/** A restaurant took an order: paid for, ingredients set aside, passed to its barista. */
public record OrderPlaced(Order order) implements BuildingEvent {}
