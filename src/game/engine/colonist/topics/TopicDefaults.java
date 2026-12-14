package game.engine.colonist.topics;

import game.engine.buildings.BuildingType;
import game.engine.colonist.mind.Ref;
import game.engine.inventory.items.ItemType;

/**
 * Privacy, pleasantness and starting opinion of a new topic, by its subject.
 * Pleasantness is a property of the topic itself, the same for every Utopian.
 * The starting opinion is the subject's base plus the owner's personal leaning (see {@link #leaning});
 * experiences then move it (see {@link game.engine.colonist.topics.experience.OpinionShaper}). Food and features start at 0: food opinions are
 * built meal by meal from taste, and flirting doesn't use opinions.
 */
public final class TopicDefaults {

    private TopicDefaults() {}

    // The author's Park example; Cafes share BuildingType.RECREATION with Parks, so they get it too.
    private static final int RECREATION_PLEASANTNESS = 80;
    private static final int RECREATION_OPINION = 60;

    /** How far a Utopian's starting opinion can lean from the base, either way. TODO author: placeholder */
    public static final int LEANING_SPREAD = 25;

    /** A new topic for the Utopian with id {@code ownerId} (-1: nobody, no leaning). */
    public static Topic create(Subject subject, int ownerId, int potency, long tick) {
        return new Topic(subject, subject.name(), privacy(subject), pleasantness(subject),
                opinion(subject, ownerId), potency, tick);
    }

    public static int privacy(Subject subject) {
        if (subject.kind() == Ref.Kind.CATEGORY) return subject.category().privacy();
        return 0; // TODO author: placeholder, everything is shareable with everyone
    }

    public static int pleasantness(Subject subject) {
        return switch (subject.kind()) {
            case CATEGORY -> subject.category().pleasantness();
            case BUILDING -> isRecreation(subject) ? RECREATION_PLEASANTNESS : 0; // TODO author: placeholder
            default -> 0; // TODO author: placeholder (items, food included; trees; Utopians)
        };
    }

    /** Starting opinion for the Utopian with id {@code ownerId}: base plus their leaning. */
    public static int opinion(Subject subject, int ownerId) {
        if (isFood(subject) || subject.kind() == Ref.Kind.FEATURE) return 0;
        return baseOpinion(subject) + leaning(subject.ref(), ownerId);
    }

    /** The same for everyone. */
    public static int baseOpinion(Subject subject) {
        return switch (subject.kind()) {
            case CATEGORY -> subject.category().defaultOpinion();
            case BUILDING -> isRecreation(subject) ? RECREATION_OPINION : 0; // TODO author: placeholder
            default -> 0; // TODO author: placeholder
        };
    }

    /**
     * A Utopian's own lean on a subject, -LEANING_SPREAD..LEANING_SPREAD: pseudo-random from their id and the
     * subject, so it's the same every time for that pair and differs between Utopians. 0 for nobody (-1).
     */
    public static int leaning(Ref ref, int ownerId) {
        if (ownerId < 0) return 0;
        long seed = ref.stableHash() * 31 + ownerId;
        return new java.util.SplittableRandom(seed).nextInt(-LEANING_SPREAD, LEANING_SPREAD + 1);
    }

    public static boolean isFood(Subject subject) {
        return subject.kind() == Ref.Kind.ITEM && subject.itemType() == ItemType.FOOD;
    }

    private static boolean isRecreation(Subject subject) {
        BuildingType type = subject.buildingType();
        return type != null && BuildingType.RECREATION.contains(type);
    }
}
