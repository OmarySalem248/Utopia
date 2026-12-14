package game.engine.actions.interactions;

import game.engine.colonist.Colonist;
import game.engine.colonist.career.profession.ProfessionRegistry;
import game.engine.colonist.mind.Ref;
import game.engine.colonist.personality.Personality;
import game.engine.colonist.personality.Quirk;
import game.engine.colonist.topics.Topic;
import game.engine.colonist.topics.TopicExchange;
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
    void wantingToFlirtIsTheFlirtersOwnMindOnly() {
        Colonist ann = utopian("Ann", 'F', 30), bob = utopian("Bob", 'M', 30);
        Random always = new Random() { @Override public double nextDouble() { return 0.99; } };
        assertTrue(FlirtAction.wantsToFlirt(ann, bob, always));
        assertTrue(FlirtAction.wantsToFlirt(ann, utopian("Old", 'M', 60), always), "age gaps are for the other to mind");
        assertTrue(FlirtAction.wantsToFlirt(utopian("Lab", 'F', 18), bob, always), "18 is of age");
        assertFalse(FlirtAction.wantsToFlirt(ann, utopian("Kid", 'M', 17), always), "a minor");
        assertFalse(FlirtAction.wantsToFlirt(ann, utopian("Cat", 'F', 30), always), "Ann is straight");

        Colonist taken = utopian("Bea", 'F', 30);
        taken.setTaken(true);
        assertTrue(FlirtAction.wantsToFlirt(ann, bob, always));
        bob.setTaken(true);
        assertTrue(FlirtAction.wantsToFlirt(ann, bob, always), "Ann can't see that Bob is taken");
        assertFalse(FlirtAction.wantsToFlirt(taken, utopian("Cy", 'M', 30), always), "Bea is taken herself");
    }

    @Test
    void theOtherSettlesItWhenTheFlirtEnds() {
        Colonist ann = utopian("Ann", 'F', 30);
        assertTrue(FlirtAction.receptive(utopian("Bob", 'M', 32), ann));
        assertFalse(FlirtAction.receptive(utopian("Cat", 'F', 30), ann), "Cat is straight");
        assertFalse(FlirtAction.receptive(utopian("Ed", 'M', 22), utopian("Dee", 'F', 31)), "too big a gap");
        Colonist taken = utopian("Bob", 'M', 30);
        taken.setTaken(true);
        assertFalse(FlirtAction.receptive(taken, ann));

        Colonist cat = utopian("Cat", 'F', 30);
        FlirtAction f = flirt(ann, cat, 0);
        assertEquals(FlirtAction.Outcome.REJECTED, f.getOutcome());
        assertEquals(-FlirtAction.REJECTION_LOSS, ann.getRelationships().get(cat).getValue(RelationshipType.ROMANTIC));
        assertEquals(0, cat.getRelationships().get(ann).getValue(RelationshipType.ROMANTIC));
        assertTrue(f.timelineText().endsWith("but they're not interested"), f.timelineText());
    }

    @Test
    void repeatedRejectionsMakeThemGiveUp() {
        Colonist ann = utopian("Ann", 'F', 30), cat = utopian("Cat", 'F', 30);
        Random always = new Random() { @Override public double nextDouble() { return 0.99; } };
        Colonist bi = new Colonist(null, "Bi", ProfessionRegistry.get("Unemployed"), 30, 1000, 1, 'F', new Personality(Map.of()));
        bi.togglesexuality('B');
        long now = 0;
        while (FlirtAction.wantsToFlirt(bi, cat, always)) {
            flirt(bi, cat, now);
            now += 1000;
            assertTrue(now < 100_000, "never gave up");
        }
        assertTrue(bi.getRelationships().get(cat).getValue(RelationshipType.ROMANTIC) <= FlirtAction.GIVE_UP);
        assertTrue(FlirtAction.wantsToFlirt(bi, ann, always), "only on Cat");
    }

    @Test
    void anEarlyRomanceGetsABiggerBoost() {
        assertEquals(20, FlirtAction.successBoost(0, 0));
        assertEquals(20, FlirtAction.successBoost(25, 14));
        assertEquals(5, FlirtAction.successBoost(25, 15), "adds up to 40: no longer early");
        assertEquals(20, FlirtAction.successBoost(-10, 30));
    }

    @Test
    void onlyAnAdultererGetsPastBeingTaken() {
        Random always = new Random() { @Override public double nextDouble() { return 0.99; } };
        Colonist ann = utopian("Ann", 'F', 30), bob = utopian("Bob", 'M', 30);
        Colonist cheat = new Colonist(null, "Cheat", ProfessionRegistry.get("Unemployed"), 30, 1000, 1, 'M',
                new Personality(Map.of()).withQuirks(Quirk.ADULTERER));
        ann.setTaken(true);
        cheat.setTaken(true);
        assertFalse(FlirtAction.wantsToFlirt(ann, bob, always));
        assertTrue(FlirtAction.wantsToFlirt(cheat, ann, always), "taken, but an Adulterer");
        assertFalse(FlirtAction.receptive(ann, cheat), "Ann is taken and faithful");
        assertTrue(FlirtAction.receptive(cheat, ann), "the Adulterer welcomes it");
    }

    @Test
    void takenOrAlreadyInLoveMeansNoFlirting() {
        Colonist ann = utopian("Ann", 'F', 30), bob = utopian("Bob", 'M', 30);
        Random always = new Random() { @Override public double nextDouble() { return 0.99; } };
        Relationship r = new Relationship(ann, bob, "None");
        ann.getRelationships().addRelationship(r);
        r.setValue(RelationshipType.ROMANTIC, 50);
        assertFalse(FlirtAction.wantsToFlirt(ann, bob, always), "past the ceiling: dates, not flirts");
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
    void chatsNeverPickFlirtingMaterial() {
        Colonist ann = utopian("Ann", 'F', 30), bob = utopian("Bob", 'M', 30);
        long now = 0;
        for (int i = 0; i < FlirtAction.FEATURES.size(); i++, now += 1000) flirt(ann, bob, now);
        Relationship annBob = ann.getRelationships().get(bob), bobAnn = bob.getRelationships().get(ann);
        annBob.setValue(RelationshipType.PLATONIC, 100); // close enough to share anything
        bobAnn.setValue(RelationshipType.PLATONIC, 100);
        Random rng = new Random(7);
        for (int i = 0; i < 50; i++) {
            assertNull(TopicExchange.choose(ann, annBob, now, rng), "Ann's only topics are Bob's features");
            assertNull(TopicExchange.choose(bob, bobAnn, now, rng), "nor Bob's");
        }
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
