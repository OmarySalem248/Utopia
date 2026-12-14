package game.engine.colonist;

import game.engine.colonist.personality.PersonalityTraits;

import java.util.EnumMap;
import java.util.Map;

/**
 * A utopian designed by the player in the Utopilab: name, sex, sexuality, personality traits and taste, plus
 * the creator-point rules that price it. Traits start at 0. The first {@link #FREE_POINTS} positive
 * points are free (none for now), every point a trait goes below 0 gives one point back, and any point past that is
 * bought with credits at a price that rises every {@link #PRICE_STEP_POINTS} points.
 */
public class UtopianDesign {

    public static final int BASE_PRICE = 1000;
    /** Positive points every design gets without paying; none for now. */
    public static final int FREE_POINTS = 0;
    public static final int TRAIT_MIN = -100;
    public static final int TRAIT_MAX = 100;
    public static final int START_AGE = 18;
    /** 24 in-game hours in a growth tube. */
    public static final long GROW_TICKS = 1440;

    /** The first bought points cost this much each... */
    public static final int POINT_BASE_PRICE = 10;
    /** ...and every this many points... */
    public static final int PRICE_STEP_POINTS = 25;
    /** ...each point costs this much more. */
    public static final int PRICE_STEP = 5;

    private final String name;
    private final char sex;
    private final char sexuality;
    private final EnumMap<PersonalityTraits, Integer> traits = new EnumMap<>(PersonalityTraits.class);
    /** Food likes: free, they cost no points. */
    private final ColonistTaste taste;

    public UtopianDesign(String name, char sex, char sexuality, Map<PersonalityTraits, Integer> traits) {
        this(name, sex, sexuality, traits, ColonistTaste.neutral());
    }

    public UtopianDesign(String name, char sex, char sexuality, Map<PersonalityTraits, Integer> traits,
                         ColonistTaste taste) {
        this.taste = taste == null ? ColonistTaste.neutral() : taste;
        this.name = name;
        this.sex = sex;
        this.sexuality = sexuality;
        for (PersonalityTraits t : PersonalityTraits.values()) {
            this.traits.put(t, Math.clamp(traits.getOrDefault(t, 0), TRAIT_MIN, TRAIT_MAX));
        }
    }

    public String getName() { return name; }
    public char getSex() { return sex; }
    public char getSexuality() { return sexuality; }
    public Map<PersonalityTraits, Integer> getTraits() { return new EnumMap<>(traits); }
    public ColonistTaste getTaste() { return taste; }

    /** Sum of the positive trait values. */
    public int pointsUsed() {
        return traits.values().stream().filter(v -> v > 0).mapToInt(Integer::intValue).sum();
    }

    /** Points given back by traits below 0. */
    public int refunds() {
        return traits.values().stream().filter(v -> v < 0).mapToInt(v -> -v).sum();
    }

    /** Points the player pays credits for: those past the free points and refunds. */
    public int boughtPoints() {
        return Math.max(0, pointsUsed() - FREE_POINTS - refunds());
    }

    /** Credits for the bought points: point k costs 10 + 5 × ((k − 1) / 25). */
    public int boughtPointCost() {
        return costOfPoints(boughtPoints());
    }

    /** Credits for {@code n} bought points. */
    public static int costOfPoints(int n) {
        int cost = 0;
        for (int k = 1; k <= n; k++) cost += POINT_BASE_PRICE + PRICE_STEP * ((k - 1) / PRICE_STEP_POINTS);
        return cost;
    }

    public int totalPrice() {
        return BASE_PRICE + boughtPointCost();
    }

    /** Whether the used points are within a lab's point cap. */
    public boolean fitsCap(int cap) {
        return pointsUsed() <= cap;
    }
}
