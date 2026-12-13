package game.engine.map.tiles;

import game.engine.colonist.mind.Ref;
import game.engine.environment.EnviroObject;
import game.engine.environment.EnviroType;

/**
 * A colonist's memory of an environmental object, as it was when the tile was last in view.
 * Like BuildingSnapshot, it is only corrected when the colonist sees the tile again, so it can be stale
 * (e.g. a tree someone else has since felled).
 */
public record EnviroSnapshot(int id, String name, EnviroType type, Coords coords,
                             int health, int maxHealth, long observedTick) {

    /** The shared key for this object in every store of a Utopian's mind. */
    public Ref ref() { return Ref.enviro(id); }

    public static EnviroSnapshot of(EnviroObject obj, Coords coords, long tick) {
        return new EnviroSnapshot(obj.getId(), obj.getName(), obj.getType(), coords,
                obj.getHealth(), obj.getMaxHealth(), tick);
    }
}
