package game.engine.colonist;

import game.engine.colonist.mind.Ref;
import game.engine.colonist.mood.Emotion;
import game.engine.colonist.topics.Topic;
import game.engine.inventory.items.Item;

/**
 * How much a Utopian fancies a food right now: their opinion of it (0 until they've tried it), with dislikes counting
 * for more the more disgusted they feel. TODO author: every number here is a placeholder.
 */
public final class FoodPreference {

    private FoodPreference() {}

    /** At 100 disgust, a dislike counts this many times over. */
    static final double PICKIEST = 3;
    /** Below this they won't touch it, unless famished. Out of reach without some disgust: opinions stop at -100. */
    static final int REFUSES_BELOW = -100;

    /** -300 (revolting) to 100 (a favourite). */
    public static int score(Colonist who, Item food) {
        Topic topic = who.getTopics().get(Ref.item(food));
        int opinion = topic == null ? 0 : topic.getOpinion();
        if (opinion >= 0) return opinion;
        return (int) Math.round(opinion * (1 + (PICKIEST - 1) * who.getMood().level(Emotion.DISGUST) / 100));
    }

    /** Too revolting to eat for now. Never when famished: disgust can't starve anyone. */
    public static boolean refuses(Colonist who, Item food) {
        return who.getHungerLevel() != HungerLevel.FAMISHED && score(who, food) < REFUSES_BELOW;
    }
}
