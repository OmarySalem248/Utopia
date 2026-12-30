package game.engine.colonist.desires;

import game.engine.colonist.mood.Mood;
import game.engine.colonist.Colonist;

/**
 * Decides, off duty, between going after a desire and recreation. One place to tweak the rule
 * (personality weighting...) without touching ActionManager.
 */
public class DesireArbiter {

    /**
     * Recreation wins while their social battery (raw points) is above the desire's urgency. Feeling low (overall mood
     * under neutral) counts for it too, a point each. TODO author: placeholder weight
     */
    public boolean prefersDesire(Desire desire, Colonist colonist, long now) {
        return desire.urgency(now) >= colonist.getSocialBattery()
                + Math.max(0, Mood.NEUTRAL - colonist.getMood().overall());
    }
}
