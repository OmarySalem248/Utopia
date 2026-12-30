package game.engine.colonist.effects;

import game.engine.colonist.topics.experience.BodyExperience;

import game.engine.colonist.Colonist;

/** Over 75 hunger with no food: a worse mood, plus 1 health every 60 ticks. */
public class StarvationEffect extends HungerEffect {

    public StarvationEffect() { super("Starvation"); }

    @Override
    protected BodyExperience.Hunger how() { return BodyExperience.Hunger.STARVING; }

    @Override
    public void tick(Colonist c, long tick) {
        super.tick(c, tick);
        if (tick % 60 == 0) c.takeDamage(1);
    }
}
