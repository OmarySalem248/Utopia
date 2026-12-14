package game.engine.event.events;

import game.engine.event.domain.PopulationEvent;
import game.engine.buildings.misc.GrowthTube;
import game.engine.buildings.misc.Utopilab;
import game.engine.colonist.UtopianDesign;

/** A utopian finished growing in a Utopilab tube and should step out into the colony. */
public record UtopianReady(GrowthTube tube, UtopianDesign design, Utopilab lab) implements PopulationEvent {
}
