package game.engine.colonist;

import game.engine.inventory.items.consumable.food.Flavour;
import game.engine.inventory.items.consumable.food.FlavourProfile;

import java.util.EnumMap;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * How much a Utopian likes each {@link Flavour}, -100..100. Owned by their ActionManager; chosen in the
 * Utopilab for designed Utopians, random for the rest. Immutable.
 */
public final class ColonistTaste {

    public static final int MIN = -100;
    public static final int MAX = 100;

    private final EnumMap<Flavour, Integer> likes = new EnumMap<>(Flavour.class);

    public ColonistTaste(Map<Flavour, Integer> likes) {
        for (Flavour f : Flavour.values()) this.likes.put(f, Math.clamp(likes.getOrDefault(f, 0), MIN, MAX));
    }

    /** Likes nothing and dislikes nothing. */
    public static ColonistTaste neutral() { return new ColonistTaste(Map.of()); }

    public static ColonistTaste random(RandomGenerator rng) {
        Map<Flavour, Integer> likes = new EnumMap<>(Flavour.class);
        for (Flavour f : Flavour.values()) likes.put(f, rng.nextInt(MIN, MAX + 1));
        return new ColonistTaste(likes);
    }

    public int like(Flavour flavour) { return likes.get(flavour); }

    public Map<Flavour, Integer> likes() { return new EnumMap<>(likes); }

    /**
     * How much they enjoy food with this profile, -100..100: their like for each flavour, weighted by how
     * strongly the food tastes of it. A food with no flavour at all gets 0.
     */
    public int reaction(FlavourProfile food) {
        int total = food.total();
        if (total == 0) return 0;
        long sum = 0;
        for (Flavour f : Flavour.values()) sum += (long) food.get(f) * likes.get(f);
        return (int) (sum / total);
    }
}
