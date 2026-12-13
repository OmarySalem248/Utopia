package game.engine.colonist.topics;

import game.engine.buildings.BuildingType;
import game.engine.colonist.mind.Ref;

/**
 * Privacy, pleasantness and starting opinion of a new topic, by its subject.
 * Pleasantness is a property of the topic itself, the same for every Utopian.
 * Personality does not shape the starting opinion yet.
 */
public final class TopicDefaults {

    private TopicDefaults() {}

    // The author's Park example; Cafes share BuildingType.RECREATION with Parks, so they get it too.
    private static final int RECREATION_PLEASANTNESS = 80;
    private static final int RECREATION_OPINION = 60;

    public static Topic create(Subject subject, int potency, long tick) {
        return new Topic(subject, subject.name(), privacy(subject), pleasantness(subject),
                opinion(subject), potency, tick);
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

    public static int opinion(Subject subject) {
        return switch (subject.kind()) {
            case CATEGORY -> subject.category().defaultOpinion();
            case BUILDING -> isRecreation(subject) ? RECREATION_OPINION : 0; // TODO author: placeholder
            default -> 0; // TODO author: placeholder
        };
    }

    private static boolean isRecreation(Subject subject) {
        BuildingType type = subject.buildingType();
        return type != null && BuildingType.RECREATION.contains(type);
    }
}
