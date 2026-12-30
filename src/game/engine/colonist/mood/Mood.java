package game.engine.colonist.mood;

import game.engine.colonist.mind.Ref;
import game.engine.colonist.topics.Subject;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * How a Utopian feels: the {@link Moodlet}s that events left behind, the {@link Emotion}s they add up to, and one
 * overall mood worked out from those.
 * <p>
 * Moodlets are keyed by what caused them ({@link Ref}) and their kind. The same thing happening again tops up what is
 * left of it, to the kind's cap, rather than adding another: ten unpaid hours are one strong moodlet.
 * <p>
 * Only the Utopian's own thread changes it: {@link MoodShaper} adds moodlets as their experiences are drained, and
 * {@link #update} runs once a tick. Everyone else (a conversation partner's thread, the UI) reads levels from an
 * immutable snapshot, without locking.
 */
public final class Mood {

    /** Overall mood with nothing going on. */
    public static final int NEUTRAL = 50;
    /** An emotion weaker than this doesn't describe them. TODO author: placeholder */
    public static final int NOTICEABLE = 20;
    /** Ticks between recounts while nothing new happens: fading takes hours. */
    private static final int RECOUNT_INTERVAL = 10;

    private record Key(Ref cause, MoodletKind kind) {}

    private record Levels(int[] emotions, int overall, Emotion dominant) {}

    private final Map<Key, Moodlet> moodlets = new HashMap<>();
    private long countedAt = Long.MIN_VALUE;
    private volatile Levels levels = new Levels(new int[Emotion.values().length], NEUTRAL, null);

    /** Something happened: a new moodlet of this strength per emotion, or a top-up of the one already there. */
    public synchronized void add(Subject cause, MoodletKind kind, Map<Emotion, Double> strengths, long tick) {
        moodlets.merge(new Key(cause.ref(), kind), new Moodlet(cause, kind, strengths, tick),
                (old, fresh) -> old.toppedUp(cause, strengths, tick));
        recount(tick);
    }

    /** Called by its owner every tick: lets moodlets fade, and forgets the ones that have. */
    public synchronized void update(long tick) {
        if (countedAt == Long.MIN_VALUE || tick - countedAt >= RECOUNT_INTERVAL) recount(tick);
    }

    private void recount(long tick) {
        countedAt = tick;
        moodlets.values().removeIf(m -> m.ticksLeft(tick) <= 0);
        int[] emotions = new int[Emotion.values().length];
        for (Emotion e : Emotion.values()) {
            double sum = 0;
            for (Moodlet m : moodlets.values()) sum += m.strengthAt(e, tick);
            emotions[e.ordinal()] = (int) Math.round(Math.min(sum, 100));
        }
        levels = new Levels(emotions, overall(emotions), dominant(emotions));
    }

    /** Joy lifts it; the strongest bad feeling counts in full and the others half. */
    private static int overall(int[] emotions) {
        int worst = 0, all = 0;
        for (Emotion e : Emotion.values()) {
            if (!e.isNegative()) continue;
            worst = Math.max(worst, emotions[e.ordinal()]);
            all += emotions[e.ordinal()];
        }
        double bad = worst + (all - worst) / 2.0;
        return (int) Math.round(Math.clamp(NEUTRAL + emotions[Emotion.JOY.ordinal()] / 2.0 - bad / 2, 0, 100));
    }

    private static Emotion dominant(int[] emotions) {
        Emotion strongest = null;
        for (Emotion e : Emotion.values()) {
            int level = emotions[e.ordinal()];
            if (level >= NOTICEABLE && (strongest == null || level > emotions[strongest.ordinal()])) strongest = e;
        }
        return strongest;
    }

    /** How strongly they feel {@code e}, 0..100: for anything that cares about one emotion. */
    public int level(Emotion e) { return levels.emotions()[e.ordinal()]; }

    /** Everything together, 0 (miserable) to 100 (delighted); {@link #NEUTRAL} with nothing going on. */
    public int overall() { return levels.overall(); }

    /** The emotion that describes them, or null if none is {@link #NOTICEABLE}. */
    public Emotion dominant() { return levels.dominant(); }

    /** One word for how they are: "Angry", or "Content" if no emotion stands out. */
    public String describe() {
        Emotion d = dominant();
        return d == null ? "Content" : d.adjective();
    }

    /** What is affecting them, as of the last recount, strongest first. */
    public synchronized List<Moodlet> active() {
        List<Moodlet> out = new ArrayList<>(moodlets.values());
        Map<Moodlet, Double> weight = new HashMap<>();
        for (Moodlet m : out) weight.put(m, total(m, countedAt));
        out.sort((a, b) -> Double.compare(weight.get(b), weight.get(a)));
        return out;
    }

    /** The tick {@link #active} is as of. */
    public synchronized long countedAt() { return countedAt; }

    /** The moodlets {@code cause} left behind. */
    public synchronized List<Moodlet> about(Ref cause) {
        List<Moodlet> out = new ArrayList<>();
        for (Moodlet m : moodlets.values()) if (m.ref().equals(cause)) out.add(m);
        return out;
    }

    /** What is behind most of {@code e}, adding up everything each cause did; null if they don't feel it. */
    public synchronized Subject mainCause(Emotion e) {
        Map<Ref, Double> byCause = new HashMap<>();
        Subject main = null;
        double most = 0;
        for (Moodlet m : moodlets.values()) {
            double sum = byCause.merge(m.ref(), m.strengthAt(e, countedAt), Double::sum);
            if (sum > most) {
                most = sum;
                main = m.cause();
            }
        }
        return main;
    }

    private static double total(Moodlet m, long tick) {
        double sum = 0;
        for (Emotion e : Emotion.values()) sum += m.strengthAt(e, tick);
        return sum;
    }
}
