package game.engine.actions.interactions;

import game.engine.colonist.mood.Emotion;
import game.engine.colonist.topics.Subject;
import game.engine.colonist.topics.experience.SocialExperience;
import game.engine.colonist.Colonist;
import game.engine.colonist.personality.PersonalityTraits;
import game.engine.colonist.topics.Topic;
import game.engine.colonist.topics.TopicExchange;
import game.engine.relationships.Relationship;
import game.engine.relationships.RelationshipType;

import java.util.random.RandomGenerator;

/**
 * Two Utopians who already dislike each other clash again, over whatever they disagree on most. The mirror of a
 * chat: platonic goes down each tick instead of up, and it drains the social battery faster. Offered by the social
 * check instead of a chat when the pair's platonic value is at or below {@link #DISLIKE}.
 */
public class ArgueAction extends InteractAction {

    /** Platonic at or below this and they may argue instead of chatting. TODO author: placeholder */
    public static final int DISLIKE = -20;

    public ArgueAction(Colonist c1, Colonist c2) {
        super(c1, c2, 6); // TODO author: placeholder length
    }

    /**
     * Whether {@code c1} picks a fight with {@code c2}: only when c1 dislikes them (platonic at or below
     * {@link #DISLIKE}, or less and less dislike the angrier c1 is), with a chance from 50% that the dislike, c1's
     * impatience and anger push up and patience pulls down.
     */
    public static boolean wantsToArgue(Colonist c1, Colonist c2, RandomGenerator rng) {
        Relationship rel = c1.getRelationships().get(c2);
        if (rel == null) return false;
        int platonic = rel.getValue(RelationshipType.PLATONIC);
        int anger = c1.getMood().level(Emotion.ANGER);
        if (platonic > DISLIKE + anger / 5) return false; // furious: anyone they don't like will do
        int patience = c1.getPersonality().getTrait(PersonalityTraits.PATIENCE);
        // TODO author: placeholder odds
        int chance = Math.clamp(50 + (DISLIKE - platonic) / 2 - patience / 4 + anger / 4, 5, 95);
        return rng.nextInt(100) < chance;
    }

    @Override public int baseCooldown() { return 120; } // TODO author: placeholder, as a chat
    @Override protected int batteryCostPerTick() { return 2; } // TODO author: placeholder drain

    @Override
    protected void onTick() {
        rel1.adjustValue(RelationshipType.PLATONIC, -1);
        rel2.adjustValue(RelationshipType.PLATONIC, -1);
    }

    @Override protected boolean usesTopics() { return true; }

    /** What they disagree on most; any topic if they share none. */
    @Override
    protected Topic chooseTopic(long now) {
        Topic worst = TopicExchange.mostDisagreed(c1, c2, rel1, rel2, now);
        return worst != null ? worst : super.chooseTopic(now);
    }

    @Override
    public String timelineText() { return "argued with " + c2.getName() + aboutTopic(); }

    @Override
    protected void onComplete() {
        c1.setStatus("Argued with " + c2.getName());
        c2.setStatus("Argued with " + c1.getName());
    }

    /** An argument for both, whatever came of the topic. */
    @Override
    protected void raiseExperiences(Subject first, Subject second) {
        c1.experience(new SocialExperience.Argued(second));
        c2.experience(new SocialExperience.Argued(first));
    }
}
