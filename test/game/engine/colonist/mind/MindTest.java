package game.engine.colonist.mind;

import game.engine.actions.colonistActions.genericMacroActions.MacroAction;
import game.engine.buildings.BuildingType;
import game.engine.colonist.ActionManager;
import game.engine.colonist.Colonist;
import game.engine.colonist.career.profession.ProfessionRegistry;
import game.engine.colonist.desires.BucketedDesireSet;
import game.engine.colonist.desires.Blocker;
import game.engine.colonist.desires.Desire;
import game.engine.colonist.desires.DesireSet;
import game.engine.colonist.personality.Personality;
import game.engine.colonist.personality.PersonalityTraits;
import game.engine.colonist.topics.Subject;
import game.engine.colonist.topics.Topic;
import game.engine.colonist.topics.TopicMemory;
import game.engine.inventory.items.consumable.food.Utopiberry;
import game.engine.map.MemoryMap;
import game.engine.map.tiles.BuildingSnapshot;
import game.engine.map.tiles.Coords;
import game.engine.map.tiles.Tile;
import game.engine.relationships.Relationship;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MindTest {

    private static Colonist utopian(String name) {
        return new Colonist(null, name, ProfessionRegistry.get("Unemployed"), 30, 1000, 1, 'F',
                new Personality(Map.of(PersonalityTraits.FRIENDLINESS, 0)));
    }

    /** A desire about a given Ref, never blocked. */
    private static Desire wanting(Ref subject) {
        return new Desire(0) {
            @Override public Ref subject() { return subject; }
            @Override public String key() { return "want:" + subject; }
            @Override public String describe() { return "test"; }
            @Override protected int baseUrgency() { return 10; }
            @Override public boolean stillWanted(ActionManager am) { return true; }
            @Override protected Blocker currentBlocker(ActionManager am) { return null; }
            @Override public MacroAction pursue(ActionManager am) { return null; }
        };
    }

    @Test
    void refsAreEqualByIdentityOnly() {
        assertEquals(Ref.building(12), new BuildingSnapshot("Park", BuildingType.SOCIAL, 12, new Coords(1, 1), 5).ref());
        assertNotEquals(Ref.building(12), Ref.enviro(12));
        assertEquals(Ref.item(new Utopiberry()), Ref.item(new Utopiberry()));
        Colonist a = utopian("A");
        assertEquals(Ref.utopian(a), Subject.of(a, 99).ref());
    }

    @Test
    void utopiansWithTheSameNameKeepSeparateRelationships() {
        Colonist me = utopian("Me"), liam1 = utopian("Liam"), liam2 = utopian("Liam");
        me.getRelationships().addRelationship(new Relationship(me, liam1, "None"));
        me.getRelationships().addRelationship(new Relationship(me, liam2, "None"));

        assertEquals(2, me.getRelationships().getAllRelationships().size());
        assertSame(liam1, me.getRelationships().get(liam1).getOther());
        assertSame(liam2, me.getRelationships().get(liam2).getOther());
    }

    @Test
    void searchesByTypeStillGoThroughTheTypeLayer() {
        MemoryMap places = new MemoryMap(new Tile(0, 0));
        BuildingSnapshot park = new BuildingSnapshot("Park", BuildingType.SOCIAL, 12, new Coords(3, 0), 0);
        places.logSnap(park);

        assertSame(park, places.getSnaps().get(BuildingType.SOCIAL).get(Ref.building(12)));
        assertSame(park, places.nearestBuilding(BuildingType.RECREATION, new Coords(0, 0)));
        assertSame(park, places.getBuildingSnap(Ref.building(12)));

        places.removeSnap(park);
        assertNull(places.getBuildingSnap(Ref.building(12)));
    }

    @Test
    void aboutGathersEveryFacetOfOneThing() {
        Colonist me = utopian("Me"), friend = utopian("Friend");
        MemoryMap places = new MemoryMap(new Tile(0, 0));
        TopicMemory topics = new TopicMemory();
        DesireSet desires = new BucketedDesireSet();
        Mind mind = new Mind(places, topics, me.getRelationships(), desires, me.getMood());

        BuildingSnapshot park = new BuildingSnapshot("Park", BuildingType.SOCIAL, 12, new Coords(3, 0), 0);
        places.logSnap(park);
        topics.experience(Subject.of(park), Topic.Source.DID, 0);
        Ref berries = Ref.item(new Utopiberry());
        topics.experience(Subject.of(new Utopiberry()), Topic.Source.DID, 0);
        Desire want = wanting(berries);
        desires.add(want, null, 0);
        me.getRelationships().addRelationship(new Relationship(me, friend, "None"));

        Mind.Knowledge p = mind.about(park.ref());
        assertSame(park, p.building());
        assertNotNull(p.topic());
        assertNull(p.relationship());
        assertTrue(p.desires().isEmpty());

        Mind.Knowledge b = mind.about(berries);
        assertNull(b.building());
        assertNotNull(b.topic());
        assertEquals(java.util.List.of(want), b.desires());

        Mind.Knowledge f = mind.about(Ref.utopian(friend));
        assertNotNull(f.relationship());
        assertNull(f.topic());

        desires.remove(want.key());
        assertTrue(mind.about(berries).desires().isEmpty(), "the Ref index follows removals");
        assertFalse(mind.about(Ref.building(99)).knowsAnything());
    }
}
