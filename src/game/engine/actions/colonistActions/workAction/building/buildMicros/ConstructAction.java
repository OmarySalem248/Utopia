package game.engine.actions.colonistActions.workAction.building.buildMicros;

import java.util.concurrent.ThreadLocalRandom;
import game.engine.actions.colonistActions.genericMicroActions.MicroAction;
import game.engine.buildings.workplaces.EngineeringHub;
import game.engine.buildings.projects.BuildingProject;
import game.engine.buildings.projects.Progress;
import game.engine.colonist.ActionManager;
import game.engine.event.events.BuildingCompleteEvent;
import game.engine.event.timeline.Category;
import game.engine.event.timeline.Importance;

/**
 * Work on a building project at its site, one unit of work per tick (give or take their mood), until it's finished.
 * Stops early if the builder isn't on the site or the project is no longer being built.
 * The builder that finishes the work completes the project and has the building placed.
 */
public class ConstructAction extends MicroAction {

    @Override
    public Category timelineCategory() { return Category.JOB; }

    private final BuildingProject project;
    private final EngineeringHub hub;

    public ConstructAction(ActionManager colonist, BuildingProject project, EngineeringHub hub) {
        super("Construct " + project.getName(), colonist);
        this.project = project;
        this.hub = hub;
    }

    @Override
    public boolean execute() {
        if (project.getProgress() != Progress.BUILDING) return true;
        if (!colonistam.getCurrentTile().same(project.getTargetTile().getCoords())) return true;

        colonist.modEnergy(-1);
        boolean done = false;
        for (int units = colonist.workUnits(ThreadLocalRandom.current()); units > 0 && !done; units--) done = project.doWork();
        setName("Construct " + project.getName() + " (" + project.getWorkProgress() + "%)");
        if (!done) return false;

        if (!project.isCompleted()) {
            if (hub != null) hub.completeProject(project);
            else project.setProgress(Progress.DONE);
            colonistam.getEventBus().engineering().fire(new BuildingCompleteEvent(project));
            finished = true;
        }
        return true;
    }

    private boolean finished = false; // this builder completed the project

    @Override
    public String timelineText() { return finished ? "finished building " + project.getName() : null; }

    @Override
    public Importance timelineImportance() { return Importance.IMPORTANT; }
}
