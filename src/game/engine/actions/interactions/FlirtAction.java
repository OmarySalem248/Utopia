package game.engine.actions.interactions;

import game.engine.colonist.mood.Mood;
import game.engine.colonist.mood.Emotion;
import game.engine.colonist.topics.experience.SocialExperience;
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
 * relationship with colonist 2, noticed the first time it comes up. Chats never pick it: flirting material only.
 * <p>
 * Whether to flirt is colonist 1's own mind only ({@link #wantsToFlirt}). Whether colonist 2 is open to it is settled
 * when it ends: if not ({@link #receptive}), it is {@link Outcome#REJECTED}; if so, the original roll:
 * d100 + both romantic values + colonist 1's romance / 10.
 */
public class FlirtAction extends InteractAction {

    /** What a Utopian can notice about another. TODO author: placeholder list */
    public static final List<String> FEATURES = List.of("eyes", "smile", "laugh", "voice", "hair");

    /** Old enough to flirt or be flirted with: lab-grown Utopians come out at this age. */
    public static final int ADULT_AGE = 18;

    /** Romantic value at which they stop flirting (dates take over, once ported). */
    private static final int ROMANTIC_CEILING = 50;

    /** A successful flirt early in a romance (both romantic values adding up to less than this)... */
    static final int EARLY_ROMANCE = 40;
    /** ...raises both by this much; later ones by {@link #LATER_BOOST}. TODO author: placeholders */
    static final int EARLY_BOOST = 20;
    static final int LATER_BOOST = 5;

    /** A rejected flirt costs the flirter this much romantic feeling... TODO author: placeholder */
    static final int REJECTION_LOSS = 5;
    /** ...and at or below this they give up on the other. TODO author: placeholder */
    static final int GIVE_UP = -20;

    /** A {@link Quirk#SEDUCTIVE} Utopian's edge: added to the wish to flirt, and to the flirt roll. TODO author: placeholders */
    static final double SEDUCTIVE_WISH = 0.1;
    static final int SEDUCTIVE_ROLL = 10;
    /** Off the wish to flirt for each point of sadness and fear. TODO author: placeholder */
    static final double LOW_MOOD_WISH = 0.0025;

    public enum Outcome { REJECTED, NOTHING, CREEPY, SUCCESS }

    private Outcome outcome = null;

    public FlirtAction(Colonist c1, Colonist c2) {
        super(c1, c2, 5); // max ticks; InteractAction's roll usually ends it sooner. TODO author: placeholder
    }

    /**
     * Whether colonist 1 feels like flirting with colonist 2, from what is in colonist 1's own mind: both of age,
     * colonist 2 is someone they are attracted to and not family, colonist 1 isn't taken (unless an
     * {@link Quirk#ADULTERER}), their own romantic feeling
     * is between {@link #GIVE_UP} and {@link #ROMANTIC_CEILING}, and a roll that their romantic feeling, or being
     * Seductive, makes likelier and sadness or fear less likely. Whether colonist 2 wants it is only found out by trying ({@link #receptive}).
     */
    public static boolean wantsToFlirt(Colonist c1, Colonist c2, RandomGenerator rng) {
        if (c1.getAge() < ADULT_AGE || c2.getAge() < ADULT_AGE) return false;
        if (!free(c1) || !c1.isAttractedTo(c2) || c1.isRelated(c2)) return false;
        Relationship r1 = c1.getRelationships().get(c2);
        int rom1 = r1 == null ? 0 : r1.getValue(ROMANTIC);
        if (rom1 >= ROMANTIC_CEILING || rom1 <= GIVE_UP) return false;
        double seductive = c1.getPersonality().has(Quirk.SEDUCTIVE) ? SEDUCTIVE_WISH : 0;
        Mood mood = c1.getMood();
        double low = (mood.level(Emotion.SADNESS) + mood.level(Emotion.FEAR)) * LOW_MOOD_WISH;
        return rng.nextDouble() + rom1 / 1000.0 + seductive - low > 0.5;
    }

    /**
     * Whether {@code target} is open to a flirt from {@code flirter}: attracted to them, not family, not taken (unless
     * an {@link Quirk#ADULTERER}), and close enough in age.
     */
    public static boolean receptive(Colonist target, Colonist flirter) {
        if (!target.isAttractedTo(flirter) || target.isRelated(flirter) || !free(target)) return false;
        int ageDiff = Math.abs(target.getAge() - flirter.getAge());
        return ageDiff <= 3 || (target.getAge() > 35 && flirter.getAge() > 35)
                || (target.getAge() > 25 && flirter.getAge() > 25 && ageDiff <= 7);
    }

    /** How much a successful flirt raises both romantic values: a lot early in a romance, less once it's going. */
    static int successBoost(int rom1, int rom2) {
        return rom1 + rom2 < EARLY_ROMANCE ? EARLY_BOOST : LATER_BOOST;
    }

    /** Not taken, or an {@link Quirk#ADULTERER}: the only thing that overrides being taken. */
    private static boolean free(Colonist c) {
        return !c.getTaken() || c.getPersonality().has(Quirk.ADULTERER);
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

    /**
     * Rejected if colonist 2 isn't {@link #receptive}: colonist 1 cools by {@link #REJECTION_LOSS}. Otherwise the
     * original flirt roll, plus {@link #SEDUCTIVE_ROLL} for a Seductive flirt.
     */
    @Override
    protected void onComplete() {
        if (!receptive(c2, c1)) {
            outcome = Outcome.REJECTED;
            rel1.adjustValue(ROMANTIC, -REJECTION_LOSS);
            c1.setStatus(c2.getName() + " isn't interested in me");
            c2.setStatus(c1.getName() + " was flirting with me. Awkward.");
            return;
        }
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
            int boost = successBoost(rel1.getValue(ROMANTIC), rel2.getValue(ROMANTIC));
            rel1.adjustValue(ROMANTIC, boost);
            rel2.adjustValue(ROMANTIC, boost);
            if (boost == EARLY_BOOST) {
                rel1.adjustValue(PLATONIC, 1);
                rel2.adjustValue(PLATONIC, 1);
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
                : outcome == Outcome.CREEPY ? ", and came across as a creep"
                : outcome == Outcome.REJECTED ? ", but they're not interested" : "";
        return "flirted with " + c2.getName() + about + result;
    }

    @Override
    protected void raiseExperiences(Subject first, Subject second) {
        c1.experience(new SocialExperience.Flirted(second, switch (outcome) {
            case SUCCESS -> SocialExperience.Flirt.MUTUAL;
            case REJECTED -> SocialExperience.Flirt.TURNED_DOWN;
            case CREEPY -> SocialExperience.Flirt.BLEW_IT;
            case NOTHING -> SocialExperience.Flirt.NOTHING;
        }));
        c2.experience(new SocialExperience.Flirted(first, switch (outcome) {
            case SUCCESS -> SocialExperience.Flirt.MUTUAL;
            case CREEPY -> SocialExperience.Flirt.CREEPED_OUT;
            case REJECTED, NOTHING -> SocialExperience.Flirt.NOTHING;
        }));
    }
}
