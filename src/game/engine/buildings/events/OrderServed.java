package game.engine.buildings.events;

import game.engine.buildings.Order;

/** A restaurant handed an order over to its customer. */
public record OrderServed(Order order) implements BuildingEvent {}
