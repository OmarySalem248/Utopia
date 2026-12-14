package game.engine.event.events;

import game.engine.event.domain.EconomyEvent;
import game.engine.buildings.Order;

/** A customer finished ordering: the order goes to the restaurant and its barista. */
public record OrderPlacedEvent(Order order) implements EconomyEvent {}
