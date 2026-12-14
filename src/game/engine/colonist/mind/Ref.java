package game.engine.colonist.mind;

import game.engine.colonist.Colonist;
import game.engine.colonist.topics.TopicCategory;
import game.engine.inventory.items.Item;

import java.util.Objects;

/**
 * The shared key for anything a Utopian can know about: identity only, no content.
 * <p>
 * Every store in a Utopian's mind keys by it: building and environment snapshots (in {@code MemoryMap},
 * still grouped by type), topics, relationships and desires. Two Utopians' Refs for the same thing are
 * equal, so the speaker's Park #12 is the listener's Park #12, and what one Utopian knows about a
 * thing can be found in every store from the same key.
 * <ul>
 *   <li>Buildings, environment objects and Utopians: the object's id.</li>
 *   <li>A feature of a Utopian (their eyes, their laugh): the Utopian's id plus the feature's name.</li>
 *   <li>Items: the item's name, since items have no individual identity (everyone's UtopiaBars are one subject).</li>
 *   <li>Categories: the {@link TopicCategory}.</li>
 * </ul>
 */
public final class Ref {

    public enum Kind { BUILDING, ENVIRO, UTOPIAN, FEATURE, ITEM, CATEGORY }

    private final Kind kind;
    private final int id;                 // object id; -1 for items and categories
    private final String key;             // item or feature name; null otherwise
    private final TopicCategory category; // null unless CATEGORY

    private Ref(Kind kind, int id, String key, TopicCategory category) {
        this.kind = kind;
        this.id = id;
        this.key = key;
        this.category = category;
    }

    public static Ref building(int id)              { return new Ref(Kind.BUILDING, id, null, null); }
    public static Ref enviro(int id)                { return new Ref(Kind.ENVIRO, id, null, null); }
    public static Ref utopian(Colonist utopian)     { return new Ref(Kind.UTOPIAN, utopian.getId(), null, null); }
    /** Something about one Utopian that others notice (their eyes): a relationship-specific subject. */
    public static Ref feature(Colonist utopian, String feature) { return new Ref(Kind.FEATURE, utopian.getId(), feature, null); }
    public static Ref item(String name)             { return new Ref(Kind.ITEM, -1, name, null); }
    public static Ref item(Item item)               { return item(item.getName()); }
    public static Ref category(TopicCategory c)     { return new Ref(Kind.CATEGORY, -1, null, c); }

    public Kind kind()                  { return kind; }
    public int id()                     { return id; }
    public String key()                 { return key; }
    public TopicCategory category()     { return category; }

    @Override
    public boolean equals(Object o) {
        return o instanceof Ref other && kind == other.kind && id == other.id
                && category == other.category && Objects.equals(key, other.key);
    }

    @Override
    public int hashCode() { return Objects.hash(kind, id, key, category); }

    /** Like hashCode, but the same in every run (enum hash codes are not), for seeding per-Utopian quirks. */
    public long stableHash() {
        long h = kind.ordinal();
        h = h * 1_000_003L + id;
        h = h * 1_000_003L + (key == null ? 0 : key.hashCode());
        h = h * 1_000_003L + (category == null ? -1 : category.ordinal());
        return h;
    }

    @Override
    public String toString() {
        return switch (kind) {
            case ITEM -> "item:" + key;
            case FEATURE -> "feature:" + id + ":" + key;
            case CATEGORY -> "category:" + category;
            default -> kind.name().toLowerCase() + ":" + id;
        };
    }
}
