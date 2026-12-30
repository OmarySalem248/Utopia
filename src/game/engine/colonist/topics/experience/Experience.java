package game.engine.colonist.topics.experience;

/**
 * Something a Utopian did, saw or went through that can give them a topic or change their mind about it.
 * Actions raise one with {@code ActionManager.experience(...)}, which fires it on the Utopian's own bus. At the
 * start of their next tick it goes to whatever subscribed: the {@link game.engine.colonist.mind.Mind}
 * ({@link OpinionShaper#react} for topics and opinions, {@code MoodShaper} for mood, and desire wake-ups) and the noticers
 * ({@link game.engine.colonist.desires.Noticer#subscribe}, for the experience types each reacts to).
 * <p>
 * Each kind of experience has its own interface in this package, holding its records:
 * <ul>
 *   <li>{@link FoodExperience}: eating (taste);</li>
 *   <li>{@link VenueExperience}: parks and cafes (going, the crowd, being served);</li>
 *   <li>{@link WorkExperience}: the job (starting, paid or unpaid hours);</li>
 *   <li>{@link WorldExperience}: things out in the world (seeing a building, buying an item, felling a tree);</li>
 *   <li>{@link HomeExperience}: home life (arriving home, changing what's in it);</li>
 *   <li>{@link MoneyExperience}: money (the wallet changing);</li>
 *   <li>{@link BodyExperience}: what their body goes through (hunger, sleep, being alone too long);</li>
 *   <li>{@link SocialExperience}: time with others (chats, arguments, jokes, flirts, becoming close or not).</li>
 * </ul>
 * To add a kind, add an interface here, permit it below and give it a branch in {@link OpinionShaper}
 * (a null branch if it never touches opinions) and in {@link game.engine.colonist.mood.MoodShaper} (an empty one if it
 * never touches mood).
 */
public sealed interface Experience
        permits FoodExperience, VenueExperience, WorkExperience, WorldExperience, HomeExperience, MoneyExperience,
        BodyExperience, SocialExperience {}
