package game.engine.colonist.topics.experience;

import game.engine.map.tiles.BuildingSnapshot;

/** Time spent at a park or cafe. Every one is about a specific venue. */
public sealed interface VenueExperience extends Experience {

    BuildingSnapshot venue();

    /** Got there to relax: a topic, no opinion yet. Raised by {@code RecreationAction} on arrival. */
    record Arrived(BuildingSnapshot venue) implements VenueExperience {}

    /**
     * Left after a visit with {@code averageCrowd} other Utopians around on average: judged against how busy they
     * like it. Raised by {@code RecreationAction} when the visit ends.
     */
    record Visited(BuildingSnapshot venue, double averageCrowd) implements VenueExperience {}

    /** Ordered and was served, or gave up waiting. Raised by {@code OrderFoodAction} when it ends. */
    record OrderOutcome(BuildingSnapshot venue, boolean served) implements VenueExperience {}
}
