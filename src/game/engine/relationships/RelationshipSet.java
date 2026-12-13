package game.engine.relationships;

import game.engine.colonist.Colonist;
import game.engine.colonist.mind.Ref;

import java.util.*;

/**
 * A Utopian's relationships, keyed by the other Utopian's {@link Ref} (their id), not their name:
 * names repeat (babies are named from a short list), ids don't.
 * <p>
 * Synchronized: interactions add and read relationships from the initiator's thread, possibly
 * not the owner's, and the UI reads them from the Swing thread. Views are returned as copies.
 */
public class RelationshipSet {
    private Colonist owner;
    private Map<Ref, Relationship> relationships;

    public RelationshipSet(Colonist owner) {
        this.owner = owner;
        this.relationships = new HashMap<>();
    }

    public synchronized void addRelationship(Relationship relationship) {
        relationships.put(Ref.utopian(relationship.getOther()), relationship);
    }

    public synchronized void removeRelationshipWith(Ref other) {
        relationships.remove(other);
    }

    /** A copy of the whole map, by the other Utopian's Ref. */
    public synchronized Map<Ref, Relationship> getRelationships() {
        return new HashMap<>(relationships);
    }

    public synchronized Relationship get(Ref other) {
        return relationships.get(other);
    }

    public Relationship get(Colonist other) {
        return get(Ref.utopian(other));
    }

    public synchronized boolean hasRelationshipWith(Colonist other) {
        return relationships.containsKey(Ref.utopian(other));
    }

    public synchronized List<Relationship> getAllRelationships() {
        return new ArrayList<>(relationships.values());
    }

    @Override
    public synchronized String toString() {
        StringBuilder sb = new StringBuilder("Relationships of " + owner.getName() + ":\n");
        for (Relationship r : relationships.values()) {
            sb.append(" - ").append(r).append("\n");
        }
        return sb.toString();
    }

    public synchronized void adjustRelationship(Colonist other, RelationshipType type, int delta) {
        Relationship r = relationships.get(Ref.utopian(other));
        if (r != null) {
            r.adjustValue(type, delta);
        }
    }

    public synchronized Relationship getOrCreate(Colonist other) {
        return relationships.computeIfAbsent(Ref.utopian(other), n -> new Relationship(owner, other, "Neutral"));
    }
}
