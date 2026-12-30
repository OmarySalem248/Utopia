package game.engine.colonist.mood;

import java.util.EnumMap;
import java.util.Map;

import static game.engine.colonist.mood.Emotion.*;

/**
 * Every kind of moodlet: how strongly it pushes each emotion, how long it takes to fade, and how far the same kind
 * from the same cause can build up. The one table to balance; {@link MoodShaper} decides when each applies and scales
 * it to the Utopian. TODO author: every number here is a placeholder.
 */
public enum MoodletKind {
    // Food and venues
    GOOD_FOOD("Ate something they like", 6, 15, Map.of(JOY, 6)),
    BAD_FOOD("Ate something they can't stand", 6, 30, Map.of(DISGUST, 8)),
    GOOD_VISIT("Had a lovely time", 10, 20, Map.of(JOY, 12)),
    BAD_VISIT("Didn't enjoy it there", 6, 12, Map.of(SADNESS, 6)),
    SERVED("Was served", 4, 8, Map.of(JOY, 3)),
    UNSERVED("Left without being served", 6, 25, Map.of(ANGER, 12)),

    // Work and money
    PAID("Got paid", 12, 8, Map.of(JOY, 1)),
    UNPAID("Wasn't paid", 24, 60, Map.of(ANGER, 8, FEAR, 4)),
    QUIT_JOB("Quit their job", 48, 30, Map.of(ANGER, 10, FEAR, 15)),
    BOUGHT("Bought something new", 24, 20, Map.of(JOY, 12)),

    // Body: raised once an hour while it lasts, so they build up to the cap
    HUNGRY("Going hungry", 12, 30, Map.of(SADNESS, 3, ANGER, 4)),
    STARVING("Starving", 12, 60, Map.of(SADNESS, 6, FEAR, 10)),
    STARVING_TO_DEATH("Starving to death", 12, 90, Map.of(SADNESS, 10, FEAR, 20));

    private final String text;
    private final int duration;
    private final int cap;
    private final Map<Emotion, Integer> strengths;

    MoodletKind(String text, int hours, int cap, Map<Emotion, Integer> strengths) {
        this.text = text;
        this.duration = hours * 60;
        this.cap = cap;
        this.strengths = new EnumMap<>(strengths);
    }

    public String text()                { return text; }
    /** Ticks it takes to fade from full strength to nothing. */
    public int duration()               { return duration; }
    /** The most any one emotion can reach in one moodlet, however often it is topped up. */
    public int cap()                    { return cap; }
    /** Points each emotion gets each time, before the Utopian's own scaling. */
    public int strength(Emotion e)      { return strengths.getOrDefault(e, 0); }
}
