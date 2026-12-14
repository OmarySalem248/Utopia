package game.engine.colonist.topics.experience;

/**
 * Something a Utopian did, saw or went through that can give them a topic or change their mind about it.
 * Actions raise one with {@code ActionManager.experience(...)}; {@link OpinionShaper#react} decides what it
 * means to that Utopian.
 * <p>
 * Each kind of experience has its own interface in this package, holding its records:
 * <ul>
 *   <li>{@link FoodExperience}: eating (taste);</li>
 *   <li>{@link VenueExperience}: parks and cafes (going, the crowd, being served);</li>
 *   <li>{@link WorkExperience}: the job (starting, paid or unpaid hours);</li>
 *   <li>{@link WorldExperience}: things out in the world (seeing a building, buying an item, felling a tree).</li>
 * </ul>
 * To add a kind, add an interface here, permit it below and give it a branch in {@link OpinionShaper}.
 */
public sealed interface Experience
        permits FoodExperience, VenueExperience, WorkExperience, WorldExperience {}
