package game.engine.actions.colonistActions.genericMicroActions;

import game.engine.colonist.ActionManager;
import game.engine.colonist.topics.experience.BodyExperience;
import game.engine.event.timeline.Category;
import game.engine.event.timeline.Importance;
import game.engine.actions.colonistActions.genericMicroActions.MicroAction;

public class SleepAction  extends MicroAction {

    @Override
    public Category timelineCategory() { return Category.HEALTH; }

    /** Ticks asleep that count as a proper sleep rather than a nap. TODO author: placeholder */
    private static final int PROPER_SLEEP = 240;

    private int tick;
    public SleepAction(ActionManager colonist) {
        this("Sleep", colonist);
    }

    protected SleepAction(String name, ActionManager colonist) {
        super(name, colonist);
        tick = 0;
    }

    @Override
    public String timelineText() { return "woke up"; }

    /** Timeline entry for dropping off to sleep. */
    protected void recordFallingAsleep() { record(Importance.PERSONAL, "went to sleep"); }

    @Override
    public boolean execute() {
        if (tick == 0) recordFallingAsleep();
        colonistam.sleep();


        tick++;
        if(tick%60 ==0) {
            colonist.modEnergy(50);
        }
        colonist.setStatus("zzzzzzzzzz");

        if (rested()){
            colonistam.wake();
            if (tick >= PROPER_SLEEP && colonistam.status().getatHome()) colonistam.experience(new BodyExperience.SleptWell());
            return true;
        }
        return false;
    }

    /** Wake once rested enough for work that's due, or fully rested. */
    protected boolean rested() {
        return (colonist.getEnergy() >= 900 && colonistam.status().getshouldWork() && !colonistam.getWorkDone())
                || colonist.getEnergy() >= 1000;
    }
}
