package game.engine.colonist.topics;

/**
 * Something a Utopian has on their mind and can talk about (see docs/TOPICS_SYSTEM.md).
 * Privacy, pleasantness, opinion and potency all run -100..100.
 * <p>
 * Potency falls by 1 every {@link #DECAY_INTERVAL} ticks. Rather than tick every topic of every Utopian,
 * it is stored with the tick it was last set and worked out on demand, stopping at 0. A topic at 0 stays in memory but is not used
 * as a conversation piece until it is reignited.
 * <p>
 * Another Utopian's thread can reignite this topic during a conversation, so access is synchronized.
 */
public final class Topic {

    /** How the Utopian came by the topic: sets the starting potency and the reignite bonus. */
    public enum Source {
        DID(50, 10), SAW(10, 5), HEARD(5, 1);

        final int startPotency;
        final int reignite;

        Source(int startPotency, int reignite) {
            this.startPotency = startPotency;
            this.reignite = reignite;
        }

        public int startPotency() { return startPotency; }
        public int reignite()     { return reignite; }
    }

    /** Ticks per -1 potency. */
    public static final int DECAY_INTERVAL = 10;
    /** Ticks a topic doesn't decay after being brought up in conversation. TODO author: placeholder length */
    public static final int STALL_TICKS = 60;

    public static final int MIN = -100;
    public static final int MAX = 100;

    private final Subject subject;
    private final String description;
    private final int privacy;
    private final int pleasantness;
    private int opinion;
    private int potency;     // as of potencyTick
    private long potencyTick; // decay counts from here; in the future while stalled

    public Topic(Subject subject, String description, int privacy, int pleasantness,
                 int opinion, int potency, long tick) {
        this.subject = subject;
        this.description = description;
        this.privacy = clamp(privacy);
        this.pleasantness = clamp(pleasantness);
        this.opinion = clamp(opinion);
        this.potency = clamp(potency);
        this.potencyTick = tick;
    }

    public Subject getSubject()      { return subject; }
    public String getDescription()   { return description; }
    public int getPrivacy()          { return privacy; }
    public int getPleasantness()     { return pleasantness; }
    public synchronized int getOpinion() { return opinion; }

    public synchronized void adjustOpinion(int delta) { opinion = clamp(opinion + delta); }

    /** Potency at {@code tick}: the stored value less 1 per {@link #DECAY_INTERVAL} ticks since, never below 0. */
    public synchronized int potencyAt(long tick) {
        if (potency <= 0) return potency;
        return (int) Math.max(0, potency - Math.max(0, tick - potencyTick) / DECAY_INTERVAL);
    }

    /** The tick potency reaches 0, if nothing reignites it. */
    synchronized long expiryTick() {
        return potencyTick + (long) Math.max(0, potency) * DECAY_INTERVAL;
    }

    /**
     * Doing, seeing or hearing about it again (or being asked): potency goes up by the source's bonus.
     * Only through {@link TopicMemory#reignite}, which keeps its active index up to date.
     */
    synchronized void reignite(Source source, long tick) {
        int current = Math.max(0, potencyAt(tick));
        if (tick < potencyTick) { // stalled: the stall carries on
            potency = clamp(current + source.reignite);
            return;
        }
        // Keep the ticks already counted towards the next -1, so reigniting doesn't pause the decay
        long partial = current > 0 ? Math.max(0, tick - potencyTick) % DECAY_INTERVAL : 0;
        potency = clamp(current + source.reignite);
        potencyTick = tick - partial;
    }

    /**
     * Brought up in conversation: potency holds where it is for {@link #STALL_TICKS}, then decays as before.
     * Only through {@link TopicMemory#stall}. A spent topic (potency 0) is not affected.
     */
    synchronized void stall(long tick) {
        int current = potencyAt(tick);
        if (current <= 0) return;
        long partial = tick >= potencyTick ? (tick - potencyTick) % DECAY_INTERVAL : 0;
        potency = current;
        potencyTick = Math.max(potencyTick, tick - partial + STALL_TICKS);
    }

    private static int clamp(int value) { return Math.clamp(value, MIN, MAX); }

    @Override
    public String toString() { return description; }
}
