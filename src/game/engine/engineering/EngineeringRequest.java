package game.engine.engineering;

import game.engine.event.domain.EngineeringEvent;
import game.engine.buildings.workplaces.Workshop;
import game.engine.crafting.CraftOrder;

/**
 * Fired by a workshop on the engineering bus when an order is placed there: some engineer
 * should come and work it. The {@link ColonyEngineeringEventQueue} hands it to the nearest hub.
 */
public record EngineeringRequest(Workshop workshop, CraftOrder order) implements EngineeringEvent {}
