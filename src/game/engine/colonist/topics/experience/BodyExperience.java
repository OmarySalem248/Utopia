package game.engine.colonist.topics.experience;

/** What their own body puts them through. Shapes mood; no topic or opinion change. */
public sealed interface BodyExperience extends Experience {

    enum Hunger { HUNGRY, STARVING, STARVING_TO_DEATH }

    /** Another hour with nothing to eat. Raised by the hunger effects. */
    record WentHungry(Hunger how) implements BodyExperience {}
}
