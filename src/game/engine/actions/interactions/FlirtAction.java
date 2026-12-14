package game.engine.actions.interactions;

import game.engine.colonist.Colonist;
import game.engine.colonist.mind.Ref;
import game.engine.colonist.personality.PersonalityTraits;
import game.engine.colonist.personality.Quirk;
import game.engine.colonist.topics.Subject;
import game.engine.colonist.topics.Topic;
import game.engine.colonist.topics.TopicExchange;
import game.engine.colonist.topics.TopicMemory;
import game.engine.relationships.Relationship;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;

import static game.engine.relationships.RelationshipType.*;

/**
 * Colonist 1 flirts with colonist 2 by making one of colonist 2's features ("Jeff's eyes") the topic.
 * The feature is a topic specific to their relationship (docs/TOPICS_SYSTEM.md): kept in colonist 1's
 * relationship with colonist 2, noticed the first time it comes up. Whether the flirt lands is the
 * original roll: d100 + both romantic values + colonist 1's romance / 10.
 */
public class FlirtAction extends InteractAction {

    /** What a Utopian can notice about another. TODO author: placeholder list */
    public static final List<String> FEATURES = List.of("eyes", "smile", "laugh", "voice", "hair");

    /** Romantic value at which they stop flirting (dates take over, once ported). */
    private static final int ROMANTIC_CEILING = 50;

    /** A {@link Quirk#SEDUCTIVE} Utopian's edge: added to the wish to flirt, and to the flirt roll. TODO author: placeholders */
    static final double SEDUCTIVE_WISH = 0.1;
    static final int SEDUCTIVE_ROLL = 10;

    public enum Outcome { NOTHING, CREEPY, SUCCESS }

    private Outcome outcome = null;

    public FlirtAction(Colonist c1, Colonist c2) {
        super(c1, c2, 5); // max ticks; InteractAction's roll usually ends it sooner. TODO author: placeholder
    }

    /**
     * Mutually attracted, unrelated adults of a suitable age gap, neither taken, not yet past
     * {@link #ROMANTIC_CEILING}, and a roll that more romance on both sides, or c1 being Seductive, makes likelier.
     */
    public static boolean wantsToFlirt(Colonist c1, Colonist c2, RandomGenerator rng) {
        if (c1.getTaken() || c2.getTaken() || !compatible(c1, c2)) return false;
        Relationship r1 = c1.getRelationships().get(c2);
        Relationship r2 = c2.getRelationships().get(c1);
        int rom1 = r1 == null ? 0 : r1.getValue(ROMANTIC);
        int rom2 = r2 == null ? 0 : r2.getValue(ROMANTIC);
        if (rom1 >= ROMANTIC_CEILING) return false;
        double seductive = c1.getPersonality().has(Quirk.SEDUCTIVE) ? SEDUCTIVE_WISH : 0;
        return rng.nextDouble() + (rom1 + rom2) / 2000.0 + seductive > 0.5;
    }

    /** Attracted both ways, not related, both adults, and close enough in age. */
    public static boolean compatible(Colonist c1, Colonist c2) {
        if (!c1.isAttractedTo(c2) || !c2.isAttractedTo(c1) || c1.isRelated(c2)) return false;
        if (c1.getAge() <= 18 || c2.getAge() <= 18) return false;
        int ageDiff = Math.abs(c1.getAge() - c2.getAge());
        return ageDiff <= 3 || (c1.getAge() > 35 && c2.getAge() > 35) || (c1.getAge() > 25 && ageDiff <= 7);
    }

    @Override
    public int baseCooldown() {
        return 240; // TODO author: placeholder
    }

    @Override
    protected int batteryCostPerTick() {
        return 1; // TODO author: placeholder drain
    }

    @Override
    protected void onTick() {}

    /**
     * A feature of colonist 2 from this relationship's topics: one not yet flirted about if possible,
     * else a newly noticed one, else any still on their mind, else notice one again.
     */
    @Override
    protected Topic chooseTopic(long now) {
        RandomGenerator rng = ThreadLocalRandom.current();
        TopicMemory ours = rel1.getTopics();
        List<Topic> known = ours.activeTopics(now, this::isFeatureOfC2);
        List<Topic> fresh = new ArrayList<>();
        for (Topic t : known) if (!rel1.hasDiscussed(t.getSubject())) fresh.add(t);
        if (!fresh.isEmpty()) return TopicExchange.weightedPick(fresh, now, rng);

        List<String> unnoticed = new ArrayList<>();
        for (String f : FEATURES) if (!ours.contains(Ref.feature(c2, f))) unnoticed.add(f);
        if (!unnoticed.isEmpty()) return notice(unnoticed.get(rng.nextInt(unnoticed.size())), now);
        if (!known.isEmpty()) return TopicExchange.weightedPick(known, now, rng);
        return notice(FEATURES.get(rng.nextInt(FEATURES.size())), now);
    }

    /** Colonist 1 notices (or notices again) a feature of colonist 2: seeing it, so a relationship topic. */
    private Topic notice(String feature, long now) {
        return rel1.getTopics().experience(Subject.feature(c2, feature, now), Topic.Source.SAW, now);
    }

    private boolean isFeatureOfC2(Topic t) {
        Ref ref = t.getSubject().ref();
        return ref.kind() == Ref.Kind.FEATURE && ref.id() == c2.getId();
    }

    /** The original flirt roll, plus {@link #SEDUCTIVE_ROLL} for a Seductive flirt. */
    @Override
    protected void onComplete() {
        double roll = ThreadLocalRandom.current().nextDouble() * 100
                + rel1.getValue(ROMANTIC) + rel2.getValue(ROMANTIC)
                + c1.getPersonality().getTrait(PersonalityTraits.ROMANCE) / 10.0
                + (c1.getPersonality().has(Quirk.SEDUCTIVE) ? SEDUCTIVE_ROLL : 0);
        if (roll > 80 && roll < 90) {
            outcome = Outcome.CREEPY;
            rel1.adjustValue(ROMANTIC, 1);
            rel2.adjustValue(ROMANTIC, -1);
            rel2.adjustValue(SEXUAL, -1);
            c1.setStatus("Just blew it with " + c2.getName() + " :((((((((((((");
            c2.setStatus(c1.getName() + " is such a creep");
        } else if (roll > 90) {
            outcome = Outcome.SUCCESS;
            if (rel1.getValue(ROMANTIC) <= 10 && rel2.getValue(ROMANTIC) <= 10) {
                rel1.adjustValue(ROMANTIC, 10);
                rel2.adjustValue(ROMANTIC, 10);
                rel1.adjustValue(PLATONIC, 1);
                rel2.adjustValue(PLATONIC, 1);
            } else {
                rel1.adjustValue(ROMANTIC, 5);
                rel2.adjustValue(ROMANTIC, 5);
            }
            c1.setStatus(c2.getName() + " seemed really into me!!!");
            c2.setStatus(c1.getName() + " is such a flirt ;)");
            if (rel1.getValue(ROMANTIC) > 50 && rel2.getValue(ROMANTIC) > 50) {
                rel1.adjustValue(SEXUAL, 2);
                rel2.adjustValue(SEXUAL, 2);
            }
        } else {
            outcome = Outcome.NOTHING;
        }
    }

    /**
     * The feature was the topic: it holds in colonist 1's mind (stalled) and becomes discussed in both
     * relationships. No opinion gap here: whether it landed was the roll in {@link #onComplete}.
     */
    @Override
    protected TopicExchange.Result discussTopic(Topic topic, long tick) {
        Subject subject = topic.getSubject();
        rel1.getTopics().stall(subject, tick);
        rel1.recordDiscussion(subject, topic.getDescription(), topic.getPleasantness(), topic.getOpinion(), tick);
        Topic theirs = rel2.getTopics().get(subject);
        rel2.recordDiscussion(subject, topic.getDescription(), topic.getPleasantness(),
                theirs != null ? theirs.getOpinion() : 0, tick);
        return null;
    }

    public Outcome getOutcome() { return outcome; }

    @Override
    public String timelineText() {
        Topic topic = getTopic();
        String about = topic == null ? "" : ", complimenting their " + topic.getSubject().ref().key();
        String result = outcome == Outcome.SUCCESS ? ": it went well"
                : outcome == Outcome.CREEPY ? ", and came across as a creep" : "";
        return "flirted with " + c2.getName() + about + result;
    }
}
