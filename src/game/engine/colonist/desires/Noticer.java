package game.engine.colonist.desires;

import game.engine.colonist.ActionManager;
import game.engine.colonist.topics.experience.Experience;
import game.engine.event.EventBus;

/**
 * Notices a kind of want from what a Utopian perceives, and notes it as a {@link Desire}. It never
 * polls: {@link #subscribe} hooks it onto each Utopian's own bus for the experiences that should make
 * it look, and it runs on that Utopian's thread when they are drained. Shared between Utopians, so
 * keep it stateless.
 */
public interface Noticer {

    /** Subscribes this noticer, for {@code am}, to the experiences on their bus it reacts to. */
    void subscribe(ActionManager am, EventBus<Experience> events);
}
