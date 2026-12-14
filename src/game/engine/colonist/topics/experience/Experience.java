package game.engine.colonist.topics.experience;

/**
 * Something a Utopian did, saw or went through that can give them a topic or change their mind about it.
 * Actions raise one with {@code ActionManager.experience(...)}. It goes into the Utopian's
 * {@link game.engine.colonist.mind.Mind} and, at the start of their next tick, to every store it concerns:
 * {@link OpinionShaper#react} for topics and opinions, and the noticers and desire wake-ups for desires
 * ({@link game.engine.colonist.desires.Noticer#triggers()} names the experience types a noticer reacts to).
 * <p>
 * Each kind of experience has its own interface in this package, holding its records:
 * <ul>
 *   <li>{@link FoodExperience}: eating (taste);</li>
 *   <li>{@link VenueExperience}: parks and cafes (going, the crowd, being served);</li>
 *   <li>{@link WorkExperience}: the job (starting, paid or unpaid hours);</li>
 *   <li>{@link WorldExperience}: things out in the world (seeing a building, buying an item, felling a tree);</li>
 *   <li>{@link HomeExperience}: home life (arriving home, changing what's in it);</li>
 *   <li>{@link MoneyExperience}: money (the wallet changing).</li>
 * </ul>
 * To add a kind, add an interface here, permit it below and give it a branch in {@link OpinionShaper}
 * (a null branch if it never touches opinions).
 */
public sealed interface Experience
        permits FoodExperience, VenueExperience, WorkExperience, WorldExperience, HomeExperience, MoneyExperience {}
