package game.engine.buildings.events;

import game.engine.crafting.CraftOrder;

/** A workshop made one more unit of {@code order}; {@code order.isOpen()} is false once it's complete. */
public record CraftOrderProgress(CraftOrder order) implements BuildingEvent {}
