package game.engine.colonist.mood;

import game.engine.colonist.mind.Ref;
import game.engine.colonist.personality.Personality;
import game.engine.colonist.personality.PersonalityTraits;
import game.engine.colonist.topics.Subject;
import game.engine.colonist.topics.Topic;
import game.engine.colonist.topics.TopicCategory;
import game.engine.colonist.topics.TopicMemory;
import game.engine.colonist.topics.experience.*;
import game.engine.relationships.Relationship;
import game.engine.relationships.RelationshipSet;

import java.util.EnumMap;
import java.util.Map;

/**
 * The one place an {@link Experience} turns into a {@link Moodlet}: the mood's counterpart of {@link OpinionShaper}.
 * One branch per kind of experience picks the moodlet; {@link #scale} then fits it to the Utopian's personality and to
 * what they think of whoever caused it. TODO author: every number here is a placeholder.
 */
public final class MoodShaper {

    /** The scaling never goes outside these. */
    static final double MIN_SCALE = 0.25;
    static final double MAX_SCALE = 2;
    /** A food opinion nearer 0 than this leaves no moodlet. */
    static final int FOOD_MATTERS = 15;

    private final Mood mood;
    private final TopicMemory topics;
    private final RelationshipSet people;
    private final Personality personality;

    public MoodShaper(Mood mood, TopicMemory topics, RelationshipSet people, Personality personality) {
        this.mood = mood;
        this.topics = topics;
        this.people = people;
        this.personality = personality;
    }

    /** Leaves whatever moodlet {@code experience} should. Runs after OpinionShaper, so opinions are up to date. */
    public void react(Experience experience, long tick) {
        switch (experience) {
            case FoodExperience food -> food(food, tick);
            case VenueExperience venue -> venue(venue, tick);
            case WorkExperience work -> work(work, tick);
            case WorldExperience world -> world(world, tick);
            case BodyExperience body -> body(body, tick);
            case HomeExperience home -> home(home, tick);
            case SocialExperience social -> social(social, tick);
            case MoneyExperience money -> {} // the wallet changes for many reasons; pay and purchases have their own
        }
    }

    /** By what they think of the food by now. */
    private void food(FoodExperience experience, long tick) {
        switch (experience) {
            case FoodExperience.Ate(var food) -> {
                Topic topic = topics.get(Ref.item(food));
                int opinion = topic == null ? 0 : topic.getOpinion();
                if (Math.abs(opinion) < FOOD_MATTERS) return;
                add(Subject.of(food), opinion > 0 ? MoodletKind.GOOD_FOOD : MoodletKind.BAD_FOOD, Math.abs(opinion) / 50.0, tick);
            }
        }
    }

    private void venue(VenueExperience experience, long tick) {
        Subject venue = Subject.of(experience.venue());
        switch (experience) {
            case VenueExperience.Arrived a -> {}
            case VenueExperience.Visited(var v, double crowd) -> {
                int reaction = OpinionShaper.visitReaction(crowd, trait(PersonalityTraits.EXTROVERSION));
                if (reaction == 0) return;
                add(venue, reaction > 0 ? MoodletKind.GOOD_VISIT : MoodletKind.BAD_VISIT,
                        Math.abs(reaction) / (double) OpinionShaper.VISIT_SWING, tick);
            }
            case VenueExperience.OrderOutcome(var v, boolean served) ->
                    add(venue, served ? MoodletKind.SERVED : MoodletKind.UNSERVED, 1, tick);
        }
    }

    private void work(WorkExperience experience, long tick) {
        Subject work = Subject.of(TopicCategory.WORK);
        switch (experience) {
            case WorkExperience.StartedWork s -> {}
            case WorkExperience.WorkedHour(boolean paid) -> add(work, paid ? MoodletKind.PAID : MoodletKind.UNPAID, 1, tick);
            case WorkExperience.QuitJob q -> add(work, MoodletKind.QUIT_JOB, 1, tick);
        }
    }

    private void world(WorldExperience experience, long tick) {
        switch (experience) {
            case WorldExperience.Bought(var item) -> add(Subject.of(item), MoodletKind.BOUGHT, 1, tick);
            case WorldExperience.Saw s -> {}
            case WorldExperience.Felled f -> {}
        }
    }

    private void body(BodyExperience experience, long tick) {
        switch (experience) {
            case BodyExperience.WentHungry(var how) -> add(Subject.of(TopicCategory.HUNGER), switch (how) {
                case HUNGRY -> MoodletKind.HUNGRY;
                case STARVING -> MoodletKind.STARVING;
                case STARVING_TO_DEATH -> MoodletKind.STARVING_TO_DEATH;
            }, 1, tick);
            case BodyExperience.Collapsed c -> add(Subject.of(TopicCategory.REST), MoodletKind.COLLAPSED, 1, tick);
            case BodyExperience.SleptWell s -> add(Subject.of(TopicCategory.REST), MoodletKind.SLEPT_WELL, 1, tick);
            // Being alone is harder the more outgoing they are
            case BodyExperience.Lonely l -> add(Subject.of(TopicCategory.COMPANY), MoodletKind.LONELY,
                    1 + trait(PersonalityTraits.EXTROVERSION) / 200.0, tick);
        }
    }

    private void home(HomeExperience experience, long tick) {
        Subject home = Subject.of(TopicCategory.HOME);
        switch (experience) {
            case HomeExperience.MovedIn m -> add(home, MoodletKind.NEW_HOME, 1, tick);
            case HomeExperience.LostHome l -> add(home, MoodletKind.HOMELESS, 1, tick);
            case HomeExperience.ArrivedHome a -> {}
            case HomeExperience.ContentsChanged c -> {} // the purchase itself has its own
        }
    }

    private void social(SocialExperience experience, long tick) {
        Subject other = experience.other();
        switch (experience) {
            case SocialExperience.Chatted(var o, boolean agreed) -> add(other, MoodletKind.NICE_CHAT, agreed ? 1.5 : 1, tick);
            case SocialExperience.Argued a -> add(other, MoodletKind.ARGUMENT, 1, tick);
            case SocialExperience.Joked(var o, var how) -> {
                switch (how) {
                    case GOT_A_LAUGH -> add(other, MoodletKind.GOT_A_LAUGH, 1, tick);
                    case LAUGHED -> add(other, MoodletKind.LAUGHED, 1, tick);
                    case FELL_FLAT, CAUSED_OFFENCE -> add(other, MoodletKind.JOKE_FELL_FLAT, 1, tick);
                    case OFFENDED -> add(other, MoodletKind.OFFENDED, 1, tick);
                    case UNAMUSED -> {}
                }
            }
            case SocialExperience.Flirted(var o, var how) -> {
                switch (how) {
                    case MUTUAL -> add(other, MoodletKind.FLIRTED, 1, tick);
                    case TURNED_DOWN, BLEW_IT -> add(other, MoodletKind.TURNED_DOWN, 1, tick);
                    case CREEPED_OUT -> add(other, MoodletKind.CREEPED_OUT, 1, tick);
                    case NOTHING -> {}
                }
            }
            case SocialExperience.BondChanged(var o, var now) -> add(other, switch (now) {
                case LOVERS -> MoodletKind.IN_LOVE;
                case BROKEN_UP -> MoodletKind.HEARTBROKEN;
                case BEST_FRIENDS -> MoodletKind.BEST_FRIEND;
                case NEMESIS -> MoodletKind.NEMESIS;
            }, 1, tick);
        }
    }

    private void add(Subject cause, MoodletKind kind, double intensity, long tick) {
        Relationship with = cause.kind() == Ref.Kind.UTOPIAN ? people.get(cause.ref()) : null;
        int closeness = with == null ? 0 : with.closeness();
        Map<Emotion, Double> strengths = new EnumMap<>(Emotion.class);
        for (Emotion e : Emotion.values()) {
            if (kind.strength(e) == 0) continue;
            strengths.put(e, kind.strength(e) * intensity * scale(e, cause.kind() == Ref.Kind.UTOPIAN, closeness, personality));
        }
        mood.add(cause, kind, strengths, tick);
    }

    /**
     * How much more (or less) than usual this Utopian feels {@code e}.
     * <ul>
     *   <li>SENSITIVITY: sadness and fear, and anger at a person, x0.5..x1.5.</li>
     *   <li>PATIENCE: anger, x1.5 (none) down to x0.5.</li>
     *   <li>EXTROVERSION: joy from people, x0.5..x1.5.</li>
     *   <li>What they think of the person who caused it: joy and sadness count for more from someone close (up to x1.5
     *       and x2), and from someone disliked the hurt turns from sadness (down to x0.5) to anger (up to x2).</li>
     * </ul>
     */
    static double scale(Emotion e, boolean social, int closeness, Personality personality) {
        double sensitivity = 1 + trait(personality, PersonalityTraits.SENSITIVITY) / 200.0;
        double liking = Math.max(closeness, 0) / 100.0, dislike = Math.max(-closeness, 0) / 100.0;
        double scale = switch (e) {
            case JOY -> social ? (1 + trait(personality, PersonalityTraits.EXTROVERSION) / 200.0) * (1 + liking / 2) : 1;
            case SADNESS -> sensitivity * (1 + liking - dislike / 2);
            case FEAR -> sensitivity;
            case ANGER -> (1 - trait(personality, PersonalityTraits.PATIENCE) / 200.0) * (social ? sensitivity : 1) * (1 + dislike);
            case DISGUST -> 1 + dislike / 2;
        };
        return Math.clamp(scale, MIN_SCALE, MAX_SCALE);
    }

    private int trait(PersonalityTraits t) { return trait(personality, t); }

    private static int trait(Personality personality, PersonalityTraits t) {
        return personality == null ? 0 : Math.clamp(personality.getTrait(t), -100, 100);
    }
}
