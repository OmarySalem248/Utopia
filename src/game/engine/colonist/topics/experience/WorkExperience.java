package game.engine.colonist.topics.experience;

/** The job. Every one is about the Work category. */
public sealed interface WorkExperience extends Experience {

    /** Set off to work. Raised by {@code ActionManager} when work is queued. */
    record StartedWork() implements WorkExperience {}

    /** An hour of work went by, paid or not. Raised by Payroll, through {@code Colonist.experience}. */
    record WorkedHour(boolean paid) implements WorkExperience {}

    /** Had enough of not being paid and quit. Raised by {@code WorkDrive}. */
    record QuitJob() implements WorkExperience {}
}
