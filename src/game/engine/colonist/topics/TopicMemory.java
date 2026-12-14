package game.engine.colonist.topics;

import game.engine.colonist.mind.Ref;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.function.Predicate;

/**
 * A store of topics keyed by the subject's {@link Ref}: a Utopian's generic topics, or the topics of one relationship.
 * <p>
 * Lookups by Ref (or subject) are hash lookups. Topics with potency above 0 are also kept in an active map, so
 * choosing something to talk about only looks at what is on the Utopian's mind, never at every topic
 * they have ever had. Potency decays without ticking (see {@link Topic}); each topic's expiry tick goes
 * on a queue, and expired topics are dropped from the active map when the memory is next used.
 * <p>
 * Synchronized: in a conversation the speaker's thread reads and reignites the listener's topics.
 * Lock order is always memory, then topic.
 */
public final class TopicMemory {

    /** Total potency a memory holds before new topics need a really high start to get in. */
    public static final int POTENCY_LIMIT = 2000;
    /** Starting potency a new topic needs once the memory is at its limit. */
    public static final int OVER_LIMIT_MIN_START = 100;

    private record Expiry(long tick, Ref ref) {}

    /** Whose topics these are (the Utopian's id; for a relationship, its owner's): shapes new opinions. -1 = nobody. */
    private final int ownerId;

    private final Map<Ref, Topic> topics = new HashMap<>();
    private final Map<Ref, Topic> active = new HashMap<>();
    private final PriorityQueue<Expiry> expiries = new PriorityQueue<>((a, b) -> Long.compare(a.tick, b.tick));

    public TopicMemory(int ownerId) { this.ownerId = ownerId; }

    /** A memory belonging to nobody in particular (tests): new opinions get no personal leaning. */
    public TopicMemory() { this(-1); }

    public int getOwnerId() { return ownerId; }

    public synchronized Topic get(Ref ref) { return topics.get(ref); }
    public Topic get(Subject subject) { return get(subject.ref()); }

    public synchronized boolean contains(Ref ref) { return topics.containsKey(ref); }

    public synchronized int size() { return topics.size(); }

    /**
     * Add a new topic, unless the memory is at its potency limit and the topic doesn't start at
     * {@link #OVER_LIMIT_MIN_START} or more. Nothing is ever dropped to make room.
     * @return the topic, or null if it didn't get in (or the subject is already known)
     */
    public synchronized Topic add(Topic topic, long tick) {
        Ref ref = topic.getSubject().ref();
        if (topics.containsKey(ref)) return null;
        if (totalPotency(tick) >= POTENCY_LIMIT && topic.potencyAt(tick) < OVER_LIMIT_MIN_START) return null;
        topics.put(ref, topic);
        track(topic, tick);
        return topic;
    }

    /** Reignite the topic on {@code subject} if there is one. @return it, or null */
    public synchronized Topic reignite(Subject subject, Topic.Source source, long tick) {
        Topic topic = topics.get(subject.ref());
        if (topic == null) return null;
        topic.reignite(source, tick);
        track(topic, tick);
        return topic;
    }

    /** The topic on {@code subject} was brought up in conversation: its decay stalls. @return it, or null */
    public synchronized Topic stall(Subject subject, long tick) {
        Topic topic = topics.get(subject.ref());
        if (topic == null) return null;
        topic.stall(tick);
        track(topic, tick);
        return topic;
    }

    /**
     * Reignite the topic on {@code subject}, or add a new one built from its defaults with the source's
     * starting potency. @return the topic, or null if a new one didn't get in
     */
    public synchronized Topic experience(Subject subject, Topic.Source source, long tick) {
        Topic known = reignite(subject, source, tick);
        if (known != null) return known;
        return add(TopicDefaults.create(subject, ownerId, source.startPotency(), tick), tick);
    }

    /**
     * Change the opinion on {@code ref}, if there is a topic on it. Only through
     * {@code OpinionShaper} (experiences) and conversations, so every opinion change has a reason.
     * @return the topic, or null
     */
    public synchronized Topic adjustOpinion(Ref ref, int delta) {
        Topic topic = topics.get(ref);
        if (topic != null && delta != 0) topic.adjustOpinion(delta);
        return topic;
    }

    /** Topics with potency above 0 at {@code tick} that pass {@code filter}; only the active ones are looked at. */
    public synchronized List<Topic> activeTopics(long tick, Predicate<Topic> filter) {
        prune(tick);
        List<Topic> out = new ArrayList<>();
        for (Topic t : active.values()) if (filter.test(t)) out.add(t);
        return out;
    }

    /** Sum of the potency of every topic at {@code tick} (only active topics have any). */
    public synchronized int totalPotency(long tick) {
        prune(tick);
        int total = 0;
        for (Topic t : active.values()) total += t.potencyAt(tick);
        return total;
    }

    private void track(Topic topic, long tick) {
        int potency = topic.potencyAt(tick);
        Ref ref = topic.getSubject().ref();
        if (potency <= 0) {
            active.remove(ref);
            return;
        }
        active.put(ref, topic);
        expiries.add(new Expiry(topic.expiryTick(), ref));
    }

    /** Drop topics whose potency has run out. A reignited topic's older expiry is just skipped. */
    private void prune(long tick) {
        while (!expiries.isEmpty() && expiries.peek().tick <= tick) {
            Ref ref = expiries.poll().ref;
            Topic topic = active.get(ref);
            if (topic != null && topic.potencyAt(tick) <= 0) active.remove(ref);
        }
    }
}
