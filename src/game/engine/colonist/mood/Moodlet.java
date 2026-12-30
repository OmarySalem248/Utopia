package game.engine.colonist.mood;

import game.engine.colonist.mind.Ref;
import game.engine.colonist.topics.Subject;

import java.util.EnumMap;
import java.util.Map;

/**
 * One reason a Utopian feels something: what caused it (a {@link Subject}, so its {@link Ref} finds everything else
 * they know about it), what kind it is, and how strongly it pushes each emotion. It fades evenly to nothing over the
 * kind's duration, worked out on demand, so nothing ticks it. Immutable: topping one up makes a new one.
 */
public final class Moodlet {

    private final Subject cause;
    private final MoodletKind kind;
    private final Map<Emotion, Double> strengths; // at startTick
    private final long startTick;

    Moodlet(Subject cause, MoodletKind kind, Map<Emotion, Double> strengths, long startTick) {
        this.cause = cause;
        this.kind = kind;
        this.strengths = new EnumMap<>(Emotion.class);
        strengths.forEach((e, s) -> this.strengths.put(e, Math.min(s, kind.cap())));
        this.startTick = startTick;
    }

    public Subject cause()      { return cause; }
    public Ref ref()            { return cause.ref(); }
    public MoodletKind kind()   { return kind; }

    /** Points it adds to {@code e} at {@code tick}. */
    public double strengthAt(Emotion e, long tick) {
        return strengths.getOrDefault(e, 0.0) * ticksLeft(tick) / kind.duration();
    }

    public long ticksLeft(long tick) {
        return Math.clamp(startTick + kind.duration() - tick, 0L, (long) kind.duration());
    }

    /** What is left of this one plus {@code more}, up to the kind's cap, fading afresh from {@code tick}. */
    Moodlet toppedUp(Subject cause, Map<Emotion, Double> more, long tick) {
        Map<Emotion, Double> sum = new EnumMap<>(Emotion.class);
        for (Emotion e : Emotion.values()) {
            double s = strengthAt(e, tick) + more.getOrDefault(e, 0.0);
            if (s > 0) sum.put(e, s);
        }
        return new Moodlet(cause, kind, sum, tick);
    }

    @Override
    public String toString() { return kind.text() + " (" + cause.name() + ")"; }
}
