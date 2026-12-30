package game.engine.colonist.topics.experience;

/** What their own body puts them through. Shapes mood; no topic or opinion change. */
public sealed interface BodyExperience extends Experience {

    enum Hunger { HUNGRY, STARVING, STARVING_TO_DEATH }

    /** Another hour with nothing to eat. Raised by the hunger effects. */
    record WentHungry(Hunger how) implements BodyExperience {}

    /** Collapsed from exhaustion. Raised by {@code ExhaustionSleepAction}. */
    record Collapsed() implements BodyExperience {}

    /** Woke rested after a proper sleep at home. Raised by {@code SleepAction}. */
    record SleptWell() implements BodyExperience {}

    /** A long time without talking to anyone. Raised by {@code ActionManager}, again and again while it lasts. */
    record Lonely() implements BodyExperience {}
}
