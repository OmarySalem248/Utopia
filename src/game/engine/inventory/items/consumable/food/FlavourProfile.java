package game.engine.inventory.items.consumable.food;

import java.util.EnumMap;
import java.util.Map;

/** How strongly a food tastes of each {@link Flavour}, 0..100; unlisted flavours are 0. Immutable. */
public final class FlavourProfile {

    private final EnumMap<Flavour, Integer> values = new EnumMap<>(Flavour.class);

    public FlavourProfile(Map<Flavour, Integer> values) {
        for (Flavour f : Flavour.values()) this.values.put(f, Math.clamp(values.getOrDefault(f, 0), 0, 100));
    }

    public static FlavourProfile of(Map<Flavour, Integer> values) { return new FlavourProfile(values); }

    public int get(Flavour flavour) { return values.get(flavour); }

    /** Sum of every flavour: how much there is to taste at all. */
    public int total() {
        int t = 0;
        for (int v : values.values()) t += v;
        return t;
    }
}
