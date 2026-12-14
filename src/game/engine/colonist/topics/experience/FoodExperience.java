package game.engine.colonist.topics.experience;

import game.engine.inventory.items.Item;

/** Eating. The opinion of a food moves with the Utopian's taste (see {@link OpinionShaper}). */
public sealed interface FoodExperience extends Experience {

    /** Ate a meal: the opinion of the food moves with their taste. Raised by {@code ConsumeAction}. */
    record Ate(Item food) implements FoodExperience {}
}
