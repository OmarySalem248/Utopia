package game.engine.colonist.topics.experience;

import game.engine.colonist.topics.Subject;

/**
 * Time with another Utopian, from one side's point of view: each of the pair gets their own. Raised by
 * {@code InteractAction} when an interaction ends. Shapes mood; the conversation itself has already changed opinions.
 */
public sealed interface SocialExperience extends Experience {

    /** The other Utopian. */
    Subject other();

    /** Talked, without a quarrel. {@code agreed}: they turned out to see something the same way. */
    record Chatted(Subject other, boolean agreed) implements SocialExperience {}

    /** Had an argument. */
    record Argued(Subject other) implements SocialExperience {}

    enum Joke {
        /** Told one that landed. */ GOT_A_LAUGH,
        /** Told one that didn't. */ FELL_FLAT,
        /** Told one that offended. */ CAUSED_OFFENCE,
        /** Heard a good one. */ LAUGHED,
        /** Heard a bad one. */ UNAMUSED,
        /** Heard one that offended them. */ OFFENDED
    }

    /** Told or heard a joke. */
    record Joked(Subject other, Joke how) implements SocialExperience {}

    enum Flirt {
        /** It went well, for either side. */ MUTUAL,
        /** Flirted, but the other isn't interested. */ TURNED_DOWN,
        /** Flirted and came across as a creep. */ BLEW_IT,
        /** Was flirted with by a creep. */ CREEPED_OUT,
        /** Nothing came of it. */ NOTHING
    }

    /** Flirted, or was flirted with. */
    record Flirted(Subject other, Flirt how) implements SocialExperience {}

    enum Bond { LOVERS, BROKEN_UP, BEST_FRIENDS, NEMESIS }

    /** Came to see the other as this (their own side only). */
    record BondChanged(Subject other, Bond now) implements SocialExperience {}
}
