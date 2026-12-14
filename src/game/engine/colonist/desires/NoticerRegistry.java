package game.engine.colonist.desires;

import game.engine.colonist.ActionManager;
import game.engine.colonist.topics.experience.Experience;
import game.engine.event.EventBus;

import java.util.List;

/** Every {@link Noticer}. Add a noticer here to give every Utopian a new kind of want. */
public final class NoticerRegistry {

    private static final List<Noticer> ALL = List.of(
            new HomeFurnishingNoticer());

    private NoticerRegistry() {}

    /** Hooks every noticer onto one Utopian's bus; called once, when their ActionManager is made. */
    public static void subscribeAll(ActionManager am, EventBus<Experience> events) {
        for (Noticer n : ALL) n.subscribe(am, events);
    }
}
