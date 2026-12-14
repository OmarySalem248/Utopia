package game.engine.actions.colonistActions.workAction;

import game.engine.actions.colonistActions.genericMacroActions.MacroAction;
import game.engine.buildings.Building;
import game.engine.buildings.EmployingBuilding;
import game.engine.colonist.ActionManager;
import game.engine.event.timeline.Category;

public abstract class WorkAction  extends MacroAction {

    @Override
    public Category timelineCategory() { return Category.JOB; }

    public WorkAction(String name, ActionManager colonist) {
        super(name, colonist);
    }

    /**
     * Called when this work stops (nothing left to do, or the shift ended).
     * Work that tracks its own timing (e.g. farming) records when it's next needed and
     * returns true, so the colonist stays off until then. Default: no reminder.
     */
    public boolean setReminder(Building building){ return false; }

    /** Set once the colonist has reached their workplace; from then on each tick marks them on duty there. */
    private boolean arrived = false;

    @Override
    public boolean execute() {
        if (colonist.getAssignedBuilding() instanceof EmployingBuilding workplace && colonistam.getTime() != null) {
            if (!arrived) arrived = colonistam.getCurrentTile().getBuilding() == workplace;
            if (arrived) workplace.markOnDuty(colonist, colonistam.getTime().tick());
        }
        return super.execute();
    }

    @Override
    public String timelineText() { return "finished work for now"; }

    /**
     * Whether this work may be ended right now because the shift is over.
     * False while in the middle of something that mustn't be dropped (e.g. carrying goods).
     * Default false: work isn't cut off at shift end unless the subclass opts in.
     */
    public boolean canStopNow(){ return false; }

    public boolean hasNothingLeftToDo(){
        return false;
    };



/*
    public WorkAction(ActionManager colonist) {
        super("Work", colonist);
    }

    @Override
    public boolean execute() {

        Resources produced = colonist.work(colonist.getProductivity());
        colonist.modEnergy(-colonist.getEffort());

        if (produced != null) {
            colonistam.getEventBus().economy().fire(new ResourceProducedEvent(produced, colonist.getName()));

        }
        return true;
    }

 */
}
