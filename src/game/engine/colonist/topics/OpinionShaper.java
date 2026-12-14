package game.engine.colonist.topics;

import game.engine.colonist.ColonistTaste;
import game.engine.colonist.personality.Personality;
import game.engine.colonist.personality.PersonalityTraits;
import game.engine.inventory.items.consumable.food.Flavoured;

/**
 * The one place an {@link Experience} turns into a topic and an opinion change. It creates or reignites the
 * topic the experience is about, then moves the opinion by an amount that depends on the Utopian (their taste,
 * their personality) and the circumstances. Every number here is a placeholder.
 */
public final class OpinionShaper {

    private OpinionShaper() {}

    /** A meal moves the food opinion by the taste reaction (-100..100) divided by this. TODO author: placeholder */
    public static final int TASTE_DIVISOR = 10;
    /** Opinion change for a visit that fits (or is the opposite of) what the Utopian wants. TODO author: placeholder */
    public static final int VISIT_SWING = 5;
    /** A crowd this big counts as packed. TODO author: placeholder */
    public static final int PACKED_CROWD = 4;
    public static final int SERVED = 2;     // TODO author: placeholder
    public static final int UNSERVED = -5;  // TODO author: placeholder
    public static final int PAID_HOUR = 1;  // TODO author: placeholder
    public static final int UNPAID_HOUR = -2; // TODO author: placeholder

    /**
     * Apply {@code experience} to {@code topics}.
     * @return the topic it touched, or null if it didn't get in (memory full)
     */
    public static Topic react(Experience experience, TopicMemory topics, ColonistTaste taste,
                              Personality personality, long tick) {
        return switch (experience) {
            case Experience.Ate(var food) -> {
                Subject s = Subject.of(food);
                int delta = food instanceof Flavoured f ? taste.reaction(f.flavour()) / TASTE_DIVISOR : 0;
                yield shape(topics, s, Topic.Source.DID, delta, tick);
            }
            case Experience.Visited(var venue, double crowd) ->
                    shape(topics, Subject.of(venue), Topic.Source.DID, visitReaction(crowd, extroversion(personality)), tick);
            case Experience.Arrived(var venue) -> shape(topics, Subject.of(venue), Topic.Source.DID, 0, tick);
            case Experience.OrderOutcome(var venue, boolean served) ->
                    shape(topics, Subject.of(venue), Topic.Source.DID, served ? SERVED : UNSERVED, tick);
            case Experience.WorkedHour(boolean paid) ->
                    shape(topics, Subject.of(TopicCategory.WORK), Topic.Source.DID, paid ? PAID_HOUR : UNPAID_HOUR, tick);
            case Experience.StartedWork() -> shape(topics, Subject.of(TopicCategory.WORK), Topic.Source.DID, 0, tick);
            case Experience.Bought(var item) -> shape(topics, Subject.of(item), Topic.Source.DID, 0, tick);
            case Experience.Felled(var tree) -> shape(topics, Subject.of(tree), Topic.Source.DID, 0, tick);
            case Experience.Saw(var building) -> shape(topics, Subject.of(building), Topic.Source.SAW, 0, tick);
        };
    }

    /**
     * How much a visit with {@code averageCrowd} others pleased a Utopian with this extroversion (-100..100):
     * +VISIT_SWING when the crowd is just what they like (introverts: empty, extroverts: packed), -VISIT_SWING
     * for the opposite.
     */
    public static int visitReaction(double averageCrowd, int extroversion) {
        double crowd = Math.min(Math.max(averageCrowd, 0), PACKED_CROWD) / PACKED_CROWD;
        double preferred = (Math.clamp(extroversion, -100, 100) + 100) / 200.0;
        return (int) Math.round(VISIT_SWING * (1 - 2 * Math.abs(crowd - preferred)));
    }

    private static int extroversion(Personality personality) {
        return personality == null ? 0 : personality.getTrait(PersonalityTraits.EXTROVERSION);
    }

    private static Topic shape(TopicMemory topics, Subject subject, Topic.Source source, int delta, long tick) {
        Topic topic = topics.experience(subject, source, tick);
        if (topic != null) topics.adjustOpinion(subject.ref(), delta);
        return topic;
    }
}
