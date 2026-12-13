package game.engine.colonist.topics;

import game.engine.buildings.BuildingType;
import game.engine.colonist.Colonist;
import game.engine.colonist.mind.Ref;
import game.engine.inventory.items.Item;
import game.engine.inventory.items.ItemType;
import game.engine.map.tiles.BuildingSnapshot;
import game.engine.map.tiles.Coords;
import game.engine.map.tiles.EnviroSnapshot;

/**
 * What a topic is about: its {@link Ref} (identity) plus what this Utopian remembers of it (name,
 * where it was and when). It never holds the live object, so a demolished building or felled tree
 * leaves a stale but valid subject.
 * <p>
 * Equality is the Ref's, so two Utopians' snapshots of Park #12 are the same subject even when they
 * saw it at different times. That is how a conversation matches the speaker's topic to the listener's.
 */
public final class Subject {

    private final Ref ref;
    // What this Utopian remembers: not part of identity
    private final String name;
    private final BuildingType buildingType; // null unless a building
    private final ItemType itemType;         // null unless an item
    private final Coords coords;             // where it was last seen; null for categories, items and Utopians
    private final long observedTick;

    private Subject(Ref ref, String name, BuildingType buildingType, ItemType itemType, Coords coords, long observedTick) {
        this.ref = ref;
        this.name = name;
        this.buildingType = buildingType;
        this.itemType = itemType;
        this.coords = coords;
        this.observedTick = observedTick;
    }

    public static Subject of(BuildingSnapshot snap) {
        return new Subject(snap.ref(), snap.getName(), snap.type(), null, snap.coords(), snap.getFirstObservedTick());
    }

    public static Subject of(EnviroSnapshot snap) {
        return new Subject(snap.ref(), snap.name(), null, null, snap.coords(), snap.observedTick());
    }

    public static Subject of(Colonist utopian, long tick) {
        return new Subject(Ref.utopian(utopian), utopian.getName(), null, null, null, tick);
    }

    /** A feature of {@code utopian} that someone noticed ("Jeff's eyes"): kept in that relationship's topics. */
    public static Subject feature(Colonist utopian, String feature, long tick) {
        return new Subject(Ref.feature(utopian, feature), utopian.getName() + "'s " + feature, null, null, null, tick);
    }

    /** A kind of item (Utopiberries, a chair): everyone's topic on it is the same subject. */
    public static Subject of(Item item) {
        return new Subject(Ref.item(item), item.getName(), null, item.getType(), null, 0);
    }

    public static Subject of(TopicCategory category) {
        return new Subject(Ref.category(category), category.description(), null, null, null, 0);
    }

    public Ref ref()                    { return ref; }
    public Ref.Kind kind()              { return ref.kind(); }
    public TopicCategory category()     { return ref.category(); }
    public String name()                { return name; }
    public BuildingType buildingType()  { return buildingType; }
    public ItemType itemType()          { return itemType; }
    public Coords coords()              { return coords; }
    public long observedTick()          { return observedTick; }

    @Override
    public boolean equals(Object o) { return o instanceof Subject other && ref.equals(other.ref); }

    @Override
    public int hashCode() { return ref.hashCode(); }

    @Override
    public String toString() { return name; }
}
