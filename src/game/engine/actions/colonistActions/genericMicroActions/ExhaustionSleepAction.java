package game.engine.actions.colonistActions.genericMicroActions;

import game.engine.colonist.ActionManager;
import game.engine.colonist.topics.experience.BodyExperience;
import game.engine.event.timeline.Importance;

/** A collapsed Utopian sleeps where they stand, just long enough to get home. */
public class ExhaustionSleepAction extends SleepAction {
    public ExhaustionSleepAction(ActionManager colonist) {
        super("Exhausted sleep", colonist);
    }

    @Override
    protected void recordFallingAsleep() {
        record(Importance.URGENT, "collapsed from exhaustion");
        colonistam.experience(new BodyExperience.Collapsed());
    }

    @Override
    protected boolean rested() {
        return colonist.getEnergy() >= 150 + colonist.getAge() * 2;
    }
}
