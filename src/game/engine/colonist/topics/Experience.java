package game.engine.colonist.topics;

import game.engine.inventory.items.Item;
import game.engine.map.tiles.BuildingSnapshot;
import game.engine.map.tiles.EnviroSnapshot;

/**
 * Something a Utopian did, saw or went through that can give them a topic or change their mind about it.
 * Actions raise one with {@code ActionManager.experience(...)}; {@link OpinionShaper#react} decides what it
 * means to that Utopian.
 */
public sealed interface Experience {

    /** Ate a meal: the opinion of the food moves with their taste. */
    record Ate(Item food) implements Experience {}

    /** Spent time at a park or cafe with {@code averageCrowd} other Utopians around on average. */
    record Visited(BuildingSnapshot venue, double averageCrowd) implements Experience {}

    /** Arrived somewhere to do something there (a recreation visit begins): a topic, no opinion yet. */
    record Arrived(BuildingSnapshot venue) implements Experience {}

    /** Ordered at a venue and was served, or gave up waiting. */
    record OrderOutcome(BuildingSnapshot venue, boolean served) implements Experience {}

    /** An hour of work went by, paid or not. */
    record WorkedHour(boolean paid) implements Experience {}

    /** Set off to work. */
    record StartedWork() implements Experience {}

    /** Bought an item. */
    record Bought(Item item) implements Experience {}

    /** Felled a tree. */
    record Felled(EnviroSnapshot tree) implements Experience {}

    /** Noticed a building for the first time. */
    record Saw(BuildingSnapshot building) implements Experience {}
}
