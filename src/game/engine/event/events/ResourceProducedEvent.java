package game.engine.event.events;

import game.engine.event.domain.EconomyEvent;
import game.engine.inventory.Resources;

public record ResourceProducedEvent(Resources produced, String sourceName) implements EconomyEvent {}
