package game.engine.colonist.topics.experience;

import game.engine.colonist.ColonistTaste;
import game.engine.colonist.topics.Subject;
import game.engine.colonist.topics.Topic;
import game.engine.colonist.topics.TopicCategory;
import game.engine.colonist.topics.TopicMemory;
import game.engine.colonist.personality.Personality;
import game.engine.colonist.personality.PersonalityTraits;
import game.engine.inventory.items.consumable.food.Flavoured;

/**
 * The one place an {@link Experience} turns into a topic and an opinion change. It creates or reignites the
 * topic the experience is about (one branch per kind of experience), then moves the opinion by an amount that depends on the Utopian (their taste,
 * their personality) and the circumstances. Every number here is a placeholder.
 */
public final class OpinionShaper {

    private OpinionShaper() {}

    /** A meal moves the food opinion by the taste reaction (-100..100) divided by this.  */
    public static final int TASTE_DIVISOR = 10;
    /** Opinion change for a visit that fits (or is the opposite of) what the Utopian wants.  */
    public static final int VISIT_SWING = 5;
    /** A crowd this big counts as packed.  */
    public static final int PACKED_CROWD = 4;
    public static final int SERVED = 2;     //
    public static final int UNSERVED = -5;
    public static final int PAID_HOUR = 1;
    public static final int UNPAID_HOUR = -2;

    /**
     * Apply {@code experience} to {@code topics}.
     * @return the topic it touched, or null if none (memory full, or an experience that only wakes desires)
     */
    public static Topic react(Experience experience, TopicMemory topics, ColonistTaste taste,
                              Personality personality, long tick) {
        return switch (experience) {
            case FoodExperience food -> food(food, topics, taste, tick);
            case VenueExperience venue -> venue(venue, topics, personality, tick);
            case WorkExperience work -> work(work, topics, tick);
            case WorldExperience world -> world(world, topics, tick);
            case HomeExperience home -> null;   // desires only, for now
            case MoneyExperience money -> null; // desires only
            case BodyExperience body -> null;   // mood only
            case SocialExperience social -> null; // mood only: TopicExchange has already moved opinions
        };
    }

    /** Meals: by taste. */
    private static Topic food(FoodExperience experience, TopicMemory topics, ColonistTaste taste, long tick) {
        return switch (experience) {
            case FoodExperience.Ate(var food) -> {
                int delta = food instanceof Flavoured f ? taste.reaction(f.flavour()) / TASTE_DIVISOR : 0;
                yield shape(topics, Subject.of(food), Topic.Source.DID, delta, tick);
            }
        };
    }

    /** Parks and cafes: the crowd against their extroversion, and whether they were served. */
    private static Topic venue(VenueExperience experience, TopicMemory topics, Personality personality, long tick) {
        int delta = switch (experience) {
            case VenueExperience.Arrived a -> 0;
            case VenueExperience.Visited(var v, double crowd) -> visitReaction(crowd, extroversion(personality));
            case VenueExperience.OrderOutcome(var v, boolean served) -> served ? SERVED : UNSERVED;
        };
        return shape(topics, Subject.of(experience.venue()), Topic.Source.DID, delta, tick);
    }

    /** The job: pay. */
    private static Topic work(WorkExperience experience, TopicMemory topics, long tick) {
        int delta = switch (experience) {
            case WorkExperience.StartedWork s -> 0;
            case WorkExperience.WorkedHour(boolean paid) -> paid ? PAID_HOUR : UNPAID_HOUR;
            case WorkExperience.QuitJob q -> 0; // the unpaid hours behind it already counted
        };
        return shape(topics, Subject.of(TopicCategory.WORK), Topic.Source.DID, delta, tick);
    }

    /** Things in the world: a topic, no opinion change yet. */
    private static Topic world(WorldExperience experience, TopicMemory topics, long tick) {
        return switch (experience) {
            case WorldExperience.Saw(var building) -> shape(topics, Subject.of(building), Topic.Source.SAW, 0, tick);
            case WorldExperience.Bought(var item) -> shape(topics, Subject.of(item), Topic.Source.DID, 0, tick);
            case WorldExperience.Felled(var tree) -> shape(topics, Subject.of(tree), Topic.Source.DID, 0, tick);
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
