package game.engine.colonist.topics;

import game.engine.buildings.BuildingType;
import game.engine.colonist.Colonist;
import game.engine.map.tiles.BuildingSnapshot;
import game.engine.map.tiles.Coords;
import game.engine.map.tiles.EnviroSnapshot;

import java.util.Objects;

/**
 * What a topic is about: a snapshot of a specific object as the Utopian knew it, or a general category.
 * It never holds the live object, so a demolished building or felled tree leaves a stale but valid subject.
 * <p>
 * Identity is the kind plus the object's id (or the category). Name, place and observed tick are only
 * what this Utopian remembers, so two Utopians' snapshots of Park #12 are equal even when they saw it
 * at different times. That is how a conversation matches the speaker's topic to the listener's.
 */
public final class Subject {

    public enum Kind { BUILDING, ENVIRO, UTOPIAN, CATEGORY }

    private final Kind kind;
    private final int id;                 // object id; -1 for a category
    private final TopicCategory category; // null unless kind == CATEGORY
    // Snapshot data: not part of identity
    private final String name;
    private final BuildingType buildingType; // null unless kind == BUILDING
    private final Coords coords;             // where it was last seen; null for categories and Utopians
    private final long observedTick;

    private Subject(Kind kind, int id, TopicCategory category, String name,
                    BuildingType buildingType, Coords coords, long observedTick) {
        this.kind = kind;
        this.id = id;
        this.category = category;
        this.name = name;
        this.buildingType = buildingType;
        this.coords = coords;
        this.observedTick = observedTick;
    }

    public static Subject of(BuildingSnapshot snap) {
        return new Subject(Kind.BUILDING, snap.id(), null, snap.getName(), snap.type(),
                snap.coords(), snap.getFirstObservedTick());
    }

    public static Subject of(EnviroSnapshot snap) {
        return new Subject(Kind.ENVIRO, snap.id(), null, snap.name(), null, snap.coords(), snap.observedTick());
    }

    public static Subject of(Colonist utopian, long tick) {
        return new Subject(Kind.UTOPIAN, utopian.getId(), null, utopian.getName(), null, null, tick);
    }

    public static Subject of(TopicCategory category) {
        return new Subject(Kind.CATEGORY, -1, category, category.description(), null, null, 0);
    }

    public Kind kind()                  { return kind; }
    public int id()                     { return id; }
    public TopicCategory category()     { return category; }
    public String name()                { return name; }
    public BuildingType buildingType()  { return buildingType; }
    public Coords coords()              { return coords; }
    public long observedTick()          { return observedTick; }

    @Override
    public boolean equals(Object o) {
        return o instanceof Subject other && kind == other.kind && id == other.id && category == other.category;
    }

    @Override
    public int hashCode() { return Objects.hash(kind, id, category); }

    @Override
    public String toString() { return name; }
}
