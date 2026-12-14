package game.engine.colonist.desires;

import game.engine.colonist.topics.experience.Experience;
import game.engine.colonist.ActionManager;
import game.engine.time.GameTime;

import java.util.Set;

/**
 * Notices a kind of want from what a Utopian perceives, and notes it as a {@link Desire}. Runs on
 * that Utopian's thread, only when one of its {@link #triggers()} happens. Shared between Utopians,
 * so keep it stateless.
 */
public interface Noticer {

    /** The experience types (records in {@code topics.experience}) that make this noticer look. */
    Set<Class<? extends Experience>> triggers();

    void notice(ActionManager am, DesireSet desires, GameTime time);
}
