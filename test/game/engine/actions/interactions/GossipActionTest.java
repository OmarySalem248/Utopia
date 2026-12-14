package game.engine.actions.interactions;

import game.engine.actions.interactions.GossipAction.Shift;
import game.engine.colonist.Colonist;
import game.engine.colonist.career.profession.ProfessionRegistry;
import game.engine.colonist.personality.Personality;
import game.engine.colonist.personality.Quirk;
import game.engine.relationships.RelationshipType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static game.engine.actions.interactions.GossipAction.BIT;
import static game.engine.actions.interactions.GossipAction.LARGE;
import static game.engine.actions.interactions.GossipAction.react;
import static org.junit.jupiter.api.Assertions.*;

class GossipActionTest {

    private static Colonist utopian(String name, Quirk... quirks) {
        return new Colonist(null, name, ProfessionRegistry.get("Unemployed"), 30, 1000, 1, 'F',
                new Personality(Map.of()).withQuirks(quirks));
    }

    private static void feels(Colonist who, Colonist about, int platonic) {
        who.getRelationships().getOrCreate(about).setValue(RelationshipType.PLATONIC, platonic);
    }

    private static int platonic(Colonist who, Colonist about) {
        return who.getRelationships().getOrCreate(about).getValue(RelationshipType.PLATONIC);
    }

    // ----- Positive gossip: U1 says nice things about U3 -----

    @Test
    void positiveLikesBoth_likesBothMoreBySameAmount() {
        assertEquals(new Shift(BIT, BIT), react(true, 30, 10));
    }

    @Test
    void positiveLikesTellerDislikesSubject_warmsToSubjectUnlessNemesis() {
        assertEquals(new Shift(0, BIT), react(true, 30, -50), "Enemies: a bit warmer to U3");
        assertEquals(new Shift(0, BIT), react(true, 30, -79));
        assertEquals(new Shift(-BIT, 0), react(true, 30, -80), "Nemesis: no change of mind, thinks less of U1");
    }

    @Test
    void positiveDislikesTellerLikesSubject_warmsToTeller() {
        assertEquals(new Shift(BIT, 0), react(true, -30, 20));
    }

    @Test
    void positiveDislikesBoth_theLeastDislikedIsDislikedMore() {
        assertEquals(new Shift(-BIT, 0), react(true, -10, -40), "U1 was disliked least");
        assertEquals(new Shift(0, -BIT), react(true, -40, -10), "U3 was disliked least");
        assertEquals(new Shift(-BIT, 0), react(true, -20, -20), "tie: U1");
    }

    // ----- Negative gossip: U1 says bad things about U3 -----

    @Test
    void negativeLikesBoth_theLeastLikedIsLikedLess() {
        assertEquals(new Shift(0, -BIT), react(false, 40, 10), "trusts U1: likes U3 less");
        assertEquals(new Shift(-BIT, 0), react(false, 10, 40), "U3 is the closer friend: likes U1 less");
        assertEquals(new Shift(0, -BIT), react(false, 20, 20), "tie: trusts U1");
    }

    @Test
    void negativeLikesTellerDislikesSubject_likesTellerMoreAndSubjectLess() {
        assertEquals(new Shift(BIT, -BIT), react(false, 30, -30));
    }

    @Test
    void negativeDislikesTellerLikesSubject_dislikesTellerMuchMore() {
        assertEquals(new Shift(-LARGE, 0), react(false, -30, 30));
    }

    @Test
    void negativeDislikesBoth_theMostDislikedIsDislikedMore() {
        assertEquals(new Shift(-BIT, 0), react(false, -40, -10), "U1 was disliked most");
        assertEquals(new Shift(0, -BIT), react(false, -10, -40), "U3 was disliked most");
        assertEquals(new Shift(-BIT, 0), react(false, -20, -20), "tie: U1");
    }

    // ----- Who gets talked about -----

    @Test
    void theSubjectIsTheStrongestFeelingAboutSomeoneAbsent() {
        Colonist ann = utopian("Ann"), bob = utopian("Bob"), cat = utopian("Cat"), dan = utopian("Dan"), eve = utopian("Eve");
        Random rng = new Random(1);
        feels(ann, bob, 90);  // the listener: never the subject
        feels(ann, cat, -60);
        feels(ann, dan, 70);  // strongest, but standing right here
        feels(ann, eve, 10);  // too weak
        assertSame(cat, GossipAction.subjectFor(ann, bob, List.of(bob, dan), rng));
        assertNull(GossipAction.subjectFor(ann, bob, List.of(bob, dan, cat), rng), "Eve is too weak a feeling");
    }

    @Test
    void aGossiperTalksAboutWeakerFeelings() {
        Colonist ann = utopian("Ann", Quirk.GOSSIPER), bob = utopian("Bob"), eve = utopian("Eve");
        feels(ann, eve, 10);
        assertSame(eve, GossipAction.subjectFor(ann, bob, List.of(), new Random(1)));
    }

    @Test
    void gossipChangesTheListenersViewsOfTellerAndSubject() {
        Colonist ann = utopian("Ann"), bob = utopian("Bob"), cat = utopian("Cat");
        feels(ann, cat, -60);   // Ann badmouths Cat
        feels(bob, ann, 30);    // Bob likes Ann
        feels(bob, cat, -10);   // and dislikes Cat
        GossipAction g = new GossipAction(ann, bob, cat);
        assertFalse(g.isPositive());
        assertTrue(g.claim(0));
        while (!g.tick()) { }
        assertEquals(30 + BIT, platonic(bob, ann));
        assertEquals(-10 - BIT, platonic(bob, cat));
        assertEquals("badmouthed Cat to Bob", g.timelineText());
    }

    @Test
    void gossipAboutAStrangerFormsAFirstImpression() {
        Colonist ann = utopian("Ann"), bob = utopian("Bob"), cat = utopian("Cat");
        feels(ann, cat, 50);    // nice things about Cat, whom Bob has never met
        GossipAction g = new GossipAction(ann, bob, cat);
        assertTrue(g.claim(0));
        while (!g.tick()) { }
        assertEquals(BIT, platonic(bob, cat));
    }
}
