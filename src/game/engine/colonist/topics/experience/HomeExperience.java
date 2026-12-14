package game.engine.colonist.topics.experience;

/** Home life. Wakes desires about the home (see the desires package); no topic or opinion change yet. */
public sealed interface HomeExperience extends Experience {

    /** Stepped into their own home. Raised by {@code ActionManager} when they arrive. */
    record ArrivedHome() implements HomeExperience {}

    /** Changed what's in their home (e.g. brought furniture back). Raised by {@code ShopAction}. */
    record ContentsChanged() implements HomeExperience {}
}
