package game.engine.colonist.desires;

import game.engine.colonist.mind.Ref;
import game.engine.buildings.BuildingType;
import game.engine.colonist.ActionManager;

import java.util.List;

/**
 * A Utopian's desires. Implementations decide how they're stored so that choosing one stays cheap
 * however many there are ({@link BucketedDesireSet} is the first). Read by the UI, so thread-safe.
 */
public interface DesireSet {

    /** Notes a desire unless one with the same key is already held; true if added. */
    boolean add(Desire desire, ActionManager am, long now);

    /** Drops the desire with this key (fulfilled, or no longer wanted). */
    void remove(String key);

    boolean has(String key);
    /** Desires about this thing ({@link Desire#subject()}), without looking at the others. */
    List<Desire> about(Ref subject);

    /** The most urgent desire nothing blocks right now, or null. Drops stale ones it comes across. */
    Desire best(ActionManager am, long now);

    /** They've just learned of a building of {@code type}: desires waiting for one are re-checked. */
    void onBuildingRemembered(BuildingType type, ActionManager am, long now);

    /** Their wallet changed: desires waiting for credits they now have are re-checked. */
    void onWalletChanged(int balance, ActionManager am, long now);

    /** Every desire held, for the UI. */
    List<Desire> all();
}
