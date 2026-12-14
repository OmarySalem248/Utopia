package game.engine.colonist.topics.experience;

/** The job. Every one is about the Work category. */
public sealed interface WorkExperience extends Experience {

    /** Set off to work. Raised by {@code ActionManager} when work is queued. */
    record StartedWork() implements WorkExperience {}

    /** An hour of work went by, paid or not. Raised by Payroll, through {@code Colonist.setOnWorkHour}. */
    record WorkedHour(boolean paid) implements WorkExperience {}
}
