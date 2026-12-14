package game.engine.event.events;

import game.engine.event.domain.EngineeringEvent;
import game.engine.buildings.projects.BuildingProject;

/** A builder finished a project: the building should now appear on its target tile. */
public record BuildingCompleteEvent(BuildingProject project) implements EngineeringEvent {
}
