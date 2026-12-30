package game.engine.colonist.effects;

import game.engine.colonist.topics.experience.BodyExperience;

import game.engine.colonist.Colonist;

/** Over 90 hunger with no food: a worse mood, plus 2 health every 30 ticks. */
public class ExtremeStarvationEffect extends HungerEffect {

    public ExtremeStarvationEffect() { super("Extreme Starvation"); }

    @Override
    protected BodyExperience.Hunger how() { return BodyExperience.Hunger.STARVING_TO_DEATH; }

    @Override
    public void tick(Colonist c, long tick) {
        super.tick(c, tick);
        if (tick % 30 == 0) c.takeDamage(2);
    }
}
