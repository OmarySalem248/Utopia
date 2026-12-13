package game.engine.colonist.topics;

import game.engine.colonist.Colonist;
import game.engine.colonist.mind.Ref;
import game.engine.relationships.Relationship;
import game.engine.relationships.RelationshipType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

/** Choosing what a conversation is about, and what talking about it does (docs/TOPICS_SYSTEM.md). */
public final class TopicExchange {

    private TopicExchange() {}

    /** Share of the gap between the two opinions taken off platonic, as a divisor (10%). */
    private static final int OPINION_GAP_DIVISOR = 10;

    /** What came of discussing a topic. {@code opinionGap} is 0 when the listener had no opinion. */
    public record Result(Subject subject, boolean listenerKnew, int opinionGap, int platonicLoss) {}

    /**
     * The speaker's pick: their active generic topics plus the relationship's, filtered by privacy against
     * how close the two are, weighted by potency. Topics not yet discussed with this Utopian come first;
     * discussed ones only when there is nothing new. Null when there is nothing to talk about.
     */
    public static Topic choose(Colonist speaker, Relationship rel, long tick, RandomGenerator rng) {
        int closeness = Math.max(0, rel.closeness());
        Predicate<Topic> shareable = t -> t.getPrivacy() <= closeness;
        List<Topic> mine = speaker.getTopics().activeTopics(tick, shareable);
        List<Topic> ours = rel.getTopics().activeTopics(tick, shareable);

        // The speaker's own topic wins over the relationship's copy of the same subject
        Set<Ref> seen = new HashSet<>();
        List<Topic> all = new ArrayList<>();
        for (Topic t : mine) if (seen.add(t.getSubject().ref())) all.add(t);
        for (Topic t : ours) if (seen.add(t.getSubject().ref())) all.add(t);

        List<Topic> fresh = new ArrayList<>();
        for (Topic t : all) if (!rel.hasDiscussed(t.getSubject().ref())) fresh.add(t);
        return weightedPick(fresh.isEmpty() ? all : fresh, tick, rng);
    }

    /**
     * Speaker talks to listener about {@code topic}. The listener hears it: a topic they know is reignited
     * and stalled (and the 10% of the gap between the two opinions comes off both sides' platonic value), one they
     * don't is added to their memory. Either way it becomes a discussed topic in both relationships.
     */
    public static Result discuss(Colonist speaker, Colonist listener, Relationship speakerRel,
                                 Relationship listenerRel, Topic topic, long tick) {
        Subject subject = topic.getSubject();
        int speakerOpinion = opinionOf(speaker, speakerRel, subject, topic.getOpinion());

        // Being brought up stalls the speaker's decay on it
        if (speaker.getTopics().stall(subject, tick) == null) speakerRel.getTopics().stall(subject, tick);

        TopicMemory theirs = listener.getTopics();
        Topic heard = theirs.reignite(subject, Topic.Source.HEARD, tick);
        if (heard != null) theirs.stall(subject, tick); // ...and the listener's, if they already knew it
        if (heard == null) heard = listenerRel.getTopics().get(subject);
        boolean knew = heard != null;

        int gap = 0;
        int loss = 0;
        if (knew) {
            gap = Math.abs(speakerOpinion - heard.getOpinion());
            loss = gap / OPINION_GAP_DIVISOR;
            if (loss > 0) {
                speakerRel.adjustValue(RelationshipType.PLATONIC, -loss);
                listenerRel.adjustValue(RelationshipType.PLATONIC, -loss);
            }
        } else {
            // TODO author: a newly heard topic starts with no opinion (0); the speaker's view doesn't rub off yet
            heard = theirs.add(new Topic(subject, topic.getDescription(), TopicDefaults.privacy(subject),
                    topic.getPleasantness(), 0, Topic.Source.HEARD.startPotency(), tick), tick);
        }

        speakerRel.recordDiscussion(subject, topic.getDescription(), topic.getPleasantness(), speakerOpinion, tick);
        int listenerOpinion = heard != null ? heard.getOpinion() : 0;
        listenerRel.recordDiscussion(subject, topic.getDescription(), topic.getPleasantness(), listenerOpinion, tick);
        return new Result(subject, knew, gap, loss);
    }

    /** The Utopian's own opinion of the subject: their generic topic, else the relationship's copy, else {@code fallback}. */
    private static int opinionOf(Colonist who, Relationship rel, Subject subject, int fallback) {
        Topic own = who.getTopics().get(subject);
        if (own != null) return own.getOpinion();
        Topic shared = rel.getTopics().get(subject);
        return shared != null ? shared.getOpinion() : fallback;
    }

    /** One of {@code candidates}, chosen with chance in proportion to potency; null if none has any. */
    public static Topic weightedPick(List<Topic> candidates, long tick, RandomGenerator rng) {
        int total = 0;
        int[] weights = new int[candidates.size()];
        for (int i = 0; i < weights.length; i++) {
            weights[i] = candidates.get(i).potencyAt(tick);
            total += weights[i];
        }
        if (total <= 0) return null;
        int roll = rng.nextInt(total);
        for (int i = 0; i < weights.length; i++) {
            roll -= weights[i];
            if (roll < 0) return candidates.get(i);
        }
        return null; // unreachable
    }
}
