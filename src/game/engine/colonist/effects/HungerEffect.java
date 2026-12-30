package game.engine.colonist.effects;

import game.engine.colonist.topics.experience.BodyExperience;
import game.engine.colonist.Colonist;

/** Over 50 hunger with no food to be found: they feel it every hour. The starvation tiers build on it. */
public class HungerEffect extends Effect {

    private static final int MOOD_INTERVAL = 60; // ticks between going-hungry experiences. TODO author: placeholder rate

    public HungerEffect() { this("Hunger"); }

    protected HungerEffect(String name) { super(name); }

    /** How bad it is, for their mood. */
    protected BodyExperience.Hunger how() { return BodyExperience.Hunger.HUNGRY; }

    @Override
    public void tick(Colonist c, long tick) {
        if (tick % MOOD_INTERVAL == 0) c.experience(new BodyExperience.WentHungry(how()));
    }
}
