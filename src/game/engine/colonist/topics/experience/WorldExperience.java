package game.engine.colonist.topics.experience;

import game.engine.inventory.items.Item;
import game.engine.map.tiles.BuildingSnapshot;
import game.engine.map.tiles.EnviroSnapshot;

/** Things out in the world: something seen, bought or felled. They give a topic but don't change opinions yet. */
public sealed interface WorldExperience extends Experience {

    /** Noticed a building for the first time. Raised by the memory map's remembered-building listener. */
    record Saw(BuildingSnapshot building) implements WorldExperience {}

    /** Bought an item. Raised by {@code ShopAction}. */
    record Bought(Item item) implements WorldExperience {}

    /** Felled a tree. Raised by {@code ChopAction}. */
    record Felled(EnviroSnapshot tree) implements WorldExperience {}
}
