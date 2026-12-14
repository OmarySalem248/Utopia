package game.engine.event.events;

import game.engine.event.domain.EconomyEvent;
import game.engine.colonist.Colonist;
import game.engine.economy.SaleSplit;

/**
 * Something was sold for {@code total} credits: the treasury divides it by {@code split}
 * ({@code seller} gets the seller's share; null sends it to the player).
 */
public record SaleEvent(int total, SaleSplit split, Colonist seller, String what) implements EconomyEvent {}
