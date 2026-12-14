package game.engine.colonist.topics;

import game.engine.colonist.Colonist;
import game.engine.colonist.mind.Ref;
import game.engine.colonist.personality.PersonalityTraits;
import game.engine.relationships.Relationship;
import game.engine.relationships.RelationshipType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

/** Choosing what a conversation is about, and what talking about it does (docs/TOPICS_SYSTEM.md). */
public final class TopicExchange {

    private TopicExchange() {}

    /** Share of the gap between the two opinions taken off platonic, as a divisor (10%). */
    private static final int OPINION_GAP_DIVISOR = 10;

    /** A disagreement this wide (or wider) can turn into an argument.  */
    public static final int ARGUMENT_GAP = 80;
    /** Extra platonic each side loses in an argument.  */
    public static final int ARGUMENT_PLATONIC_LOSS = 5;
    /** How far each side digs in (opinion moves further toward their own side) in an argument.  */
    public static final int DIG_IN = 2;

    /**
     * What came of discussing a topic. {@code opinionGap} is 0 when the listener had no opinion;
     * {@code platonicLoss} includes the argument's extra loss.
     */
    public record Result(Subject subject, boolean listenerKnew, int opinionGap, int platonicLoss, boolean argued) {}

    /**
     * The speaker's pick: their active generic topics plus the relationship's, filtered by privacy against
     * how close the two are, weighted by potency. Never a feature (flirting material). Topics not yet discussed with
     * this Utopian come first; discussed ones only when there is nothing new. Null when there is nothing to talk about.
     */
    public static Topic choose(Colonist speaker, Relationship rel, long tick, RandomGenerator rng) {
        int closeness = Math.max(0, rel.closeness());
        // Flirting material (features) is for FlirtAction only, never small talk
        Predicate<Topic> shareable = t -> t.getPrivacy() <= closeness && t.getSubject().kind() != Ref.Kind.FEATURE;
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
        return discuss(speaker, listener, speakerRel, listenerRel, topic, tick, ThreadLocalRandom.current());
    }

    /**
     * As {@link #discuss(Colonist, Colonist, Relationship, Relationship, Topic, long)}, and when both knew the
     * topic and disagree by {@link #ARGUMENT_GAP} or more, it can turn into an argument (see {@link #argumentChance}):
     * both lose another {@link #ARGUMENT_PLATONIC_LOSS} platonic and dig in by {@link #DIG_IN}.
     */
    public static Result discuss(Colonist speaker, Colonist listener, Relationship speakerRel,
                                 Relationship listenerRel, Topic topic, long tick, RandomGenerator rng) {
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
        boolean argued = false;
        if (knew) {
            int listenerOpinion = heard.getOpinion();
            gap = Math.abs(speakerOpinion - listenerOpinion);
            loss = gap / OPINION_GAP_DIVISOR;
            if (rng.nextDouble() < argumentChance(gap, speaker, listener)) {
                argued = true;
                loss += ARGUMENT_PLATONIC_LOSS;
                int speakerSide = speakerOpinion >= listenerOpinion ? 1 : -1;
                digIn(speaker, speakerRel, subject, speakerSide * DIG_IN);
                digIn(listener, listenerRel, subject, -speakerSide * DIG_IN);
                speakerOpinion = opinionOf(speaker, speakerRel, subject, speakerOpinion);
            }
            if (loss > 0) {
                speakerRel.adjustValue(RelationshipType.PLATONIC, -loss);
                listenerRel.adjustValue(RelationshipType.PLATONIC, -loss);
            }
        } else {
            // A newly heard topic gets the listener's own starting view (none for food: they haven't tasted it);
            // the speaker's view doesn't rub off, and there's no penalty on first hearing
            heard = theirs.add(new Topic(subject, topic.getDescription(), TopicDefaults.privacy(subject),
                    topic.getPleasantness(), TopicDefaults.opinion(subject, listener.getId()),
                    Topic.Source.HEARD.startPotency(), tick), tick);
        }

        speakerRel.recordDiscussion(subject, topic.getDescription(), topic.getPleasantness(), speakerOpinion, tick);
        int listenerOpinion = opinionOf(listener, listenerRel, subject, 0);
        listenerRel.recordDiscussion(subject, topic.getDescription(), topic.getPleasantness(), listenerOpinion, tick);
        return new Result(subject, knew, gap, loss, argued);
    }

    /**
     * Chance a disagreement of {@code gap} turns into an argument: 0 below {@link #ARGUMENT_GAP}, rising to 1 at
     * the widest gap (200), scaled by how impatient the two are (average PATIENCE -100: x1.5, 100: x0.5).
     */
    public static double argumentChance(int gap, Colonist a, Colonist b) {
        if (gap < ARGUMENT_GAP) return 0;
        double base = (gap - ARGUMENT_GAP) / (200.0 - ARGUMENT_GAP);
        double patience = (a.getPersonality().getTrait(PersonalityTraits.PATIENCE)
                + b.getPersonality().getTrait(PersonalityTraits.PATIENCE)) / 2.0;
        double temper = 1 - Math.clamp(patience, -100, 100) / 200.0; // 0.5 (patient) .. 1.5 (impatient)
        return Math.min(1, base * temper);
    }

    /** Move {@code who}'s opinion of {@code subject} by {@code delta}, wherever they hold it. */
    private static void digIn(Colonist who, Relationship rel, Subject subject, int delta) {
        if (who.getTopics().adjustOpinion(subject.ref(), delta) == null) rel.getTopics().adjustOpinion(subject.ref(), delta);
    }

    /**
     * The topic {@code speaker} and {@code listener} disagree on most: among the speaker's active topics (their
     * own and the relationship's) that the listener also has an opinion on, the widest gap. Null if none.
     */
    public static Topic mostDisagreed(Colonist speaker, Colonist listener, Relationship speakerRel,
                                      Relationship listenerRel, long tick) {
        Topic best = null;
        int bestGap = -1;
        List<Topic> candidates = new ArrayList<>(speaker.getTopics().activeTopics(tick, t -> true));
        candidates.addAll(speakerRel.getTopics().activeTopics(tick, t -> true));
        for (Topic t : candidates) {
            Subject s = t.getSubject();
            if (s.kind() == Ref.Kind.FEATURE) continue; // flirting material, not an opinion
            Topic theirs = listener.getTopics().get(s);
            if (theirs == null) theirs = listenerRel.getTopics().get(s);
            if (theirs == null) continue;
            int gap = Math.abs(opinionOf(speaker, speakerRel, s, t.getOpinion()) - theirs.getOpinion());
            if (gap > bestGap) { bestGap = gap; best = t; }
        }
        return best;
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
