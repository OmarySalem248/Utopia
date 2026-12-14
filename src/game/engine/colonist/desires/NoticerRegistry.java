package game.engine.colonist.desires;

import game.engine.colonist.topics.experience.Experience;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Every {@link Noticer}, by the experience types that trigger it. Add a noticer here to give every Utopian a new kind of want. */
public final class NoticerRegistry {

    private static final List<Noticer> ALL = List.of(
            new HomeFurnishingNoticer());

    private static final Map<Class<? extends Experience>, List<Noticer>> BY_TRIGGER = new HashMap<>();

    static {
        for (Noticer n : ALL) {
            for (Class<? extends Experience> t : n.triggers()) BY_TRIGGER.computeIfAbsent(t, k -> new ArrayList<>()).add(n);
        }
        BY_TRIGGER.replaceAll((t, list) -> Collections.unmodifiableList(list));
    }

    private NoticerRegistry() {}

    /** The noticers that react to experiences of type {@code trigger} (none: empty). */
    public static List<Noticer> forTrigger(Class<? extends Experience> trigger) {
        return BY_TRIGGER.getOrDefault(trigger, List.of());
    }
}
