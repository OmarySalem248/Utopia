package game.engine.actions.interactions;

import game.engine.colonist.Colonist;
import game.engine.colonist.career.profession.ProfessionRegistry;
import game.engine.colonist.mind.Ref;
import game.engine.colonist.personality.Personality;
import game.engine.colonist.personality.Quirk;
import game.engine.colonist.topics.Topic;
import game.engine.relationships.Relationship;
import game.engine.relationships.RelationshipType;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class FlirtActionTest {

    private static Colonist utopian(String name, char sex, int age) {
        return new Colonist(null, name, ProfessionRegistry.get("Unemployed"), age, 1000, 1, sex,
                new Personality(Map.of()));
    }

    /** Runs a flirt to the end; returns it. */
    private static FlirtAction flirt(Colonist a, Colonist b, long now) {
        FlirtAction f = new FlirtAction(a, b);
        assertTrue(f.claim(now));
        while (!f.tick()) { }
        return f;
    }

    @Test
    void onlyAttractedUnrelatedAdultsOfASuitableAgeAreCompatible() {
        Colonist ann = utopian("Ann", 'F', 30), bob = utopian("Bob", 'M', 32);
        assertTrue(FlirtAction.compatible(ann, bob));
        assertFalse(FlirtAction.compatible(ann, utopian("Cat", 'F', 30)), "both straight, same sex");
        assertFalse(FlirtAction.compatible(ann, utopian("Kid", 'M', 17)), "a minor");
        assertFalse(FlirtAction.compatible(utopian("Dee", 'F', 22), utopian("Ed", 'M', 31)), "too big a gap");
    }

    @Test
    void takenOrAlreadyInLoveMeansNoFlirting() {
        Colonist ann = utopian("Ann", 'F', 30), bob = utopian("Bob", 'M', 30);
        Random always = new Random() { @Override public double nextDouble() { return 0.99; } };
        assertTrue(FlirtAction.wantsToFlirt(ann, bob, always));

        Relationship r = new Relationship(ann, bob, "None");
        ann.getRelationships().addRelationship(r);
        r.setValue(RelationshipType.ROMANTIC, 50);
        assertFalse(FlirtAction.wantsToFlirt(ann, bob, always), "past the ceiling: dates, not flirts");

        r.setValue(RelationshipType.ROMANTIC, 0);
        bob.setTaken(true);
        assertFalse(FlirtAction.wantsToFlirt(ann, bob, always));
    }

    @Test
    void aSeductiveUtopianFlirtsMoreReadily() {
        Colonist ann = utopian("Ann", 'F', 30), bob = utopian("Bob", 'M', 30);
        Colonist vamp = new Colonist(null, "Vamp", ProfessionRegistry.get("Unemployed"), 30, 1000, 1, 'F',
                new Personality(Map.of()).withQuirks(Quirk.SEDUCTIVE));
        Random justUnder = new Random() { @Override public double nextDouble() { return 0.45; } };
        assertFalse(FlirtAction.wantsToFlirt(ann, bob, justUnder));
        assertTrue(FlirtAction.wantsToFlirt(vamp, bob, justUnder));
    }

    @Test
    void aFlirtIsAboutAFeatureOfTheOtherKeptInTheRelationship() {
        Colonist ann = utopian("Ann", 'F', 30), bob = utopian("Bob", 'M', 30);
        FlirtAction f = flirt(ann, bob, 0);

        Topic topic = f.getTopic();
        Ref ref = topic.getSubject().ref();
        assertEquals(Ref.Kind.FEATURE, ref.kind());
        assertEquals(bob.getId(), ref.id());
        assertTrue(FlirtAction.FEATURES.contains(ref.key()));

        Relationship annBob = ann.getRelationships().get(bob), bobAnn = bob.getRelationships().get(ann);
        assertNotNull(annBob.getTopics().get(ref), "a relationship topic, not a generic one");
        assertNull(ann.getTopics().get(ref));
        assertTrue(annBob.hasDiscussed(ref));
        assertTrue(bobAnn.hasDiscussed(ref));
        assertNotNull(f.getOutcome());
        assertTrue(f.timelineText().contains("complimenting their " + ref.key()), f.timelineText());
    }

    @Test
    void newFeaturesComeBeforeOnesAlreadyFlirtedAbout() {
        Colonist ann = utopian("Ann", 'F', 30), bob = utopian("Bob", 'M', 30);
        Set<String> seen = new HashSet<>();
        long now = 0;
        for (int i = 0; i < FlirtAction.FEATURES.size(); i++) {
            seen.add(flirt(ann, bob, now).getTopic().getSubject().ref().key());
            now += 1000; // past the cooldown
        }
        assertEquals(new HashSet<>(FlirtAction.FEATURES), seen, "every feature once before any repeat");
        // Everything has been flirted about: an old one comes up again
        assertTrue(FlirtAction.FEATURES.contains(flirt(ann, bob, now).getTopic().getSubject().ref().key()));
    }
}
