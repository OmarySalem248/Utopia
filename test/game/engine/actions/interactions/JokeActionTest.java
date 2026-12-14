package game.engine.actions.interactions;

import game.engine.actions.interactions.JokeAction.Outcome;
import game.engine.colonist.Colonist;
import game.engine.colonist.career.profession.ProfessionRegistry;
import game.engine.colonist.personality.Personality;
import game.engine.colonist.personality.Quirk;
import game.engine.relationships.RelationshipType;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Random;

import static game.engine.actions.interactions.JokeAction.react;
import static game.engine.colonist.personality.PersonalityTraits.*;
import static org.junit.jupiter.api.Assertions.*;

class JokeActionTest {

    private static Personality p(int humour, int sensitivity, Quirk... quirks) {
        return new Personality(Map.of(HUMOUR, humour, SENSITIVITY, sensitivity)).withQuirks(quirks);
    }

    /** How many of the 100 possible offence rolls end in offence, with a quality roll that would land. */
    private static int offences(Personality teller, Personality listener) {
        int n = 0;
        for (int roll = 1; roll <= 100; roll++) if (react(teller, listener, true, 100, roll) == Outcome.OFFENDED) n++;
        return n;
    }

    @Test
    void onlyCrudeJokesOffend() {
        Personality touchy = p(0, 100);
        for (int roll = 1; roll <= 100; roll++) assertNotEquals(Outcome.OFFENDED, react(p(0, 0), touchy, false, 50, roll));
        assertTrue(offences(p(0, 0, Quirk.TASTELESS), touchy) > 90);
    }

    @Test
    void sensitivityMakesOffenceLikelier() {
        Personality teller = p(0, 0, Quirk.TASTELESS);
        assertTrue(offences(teller, p(0, 60)) > offences(teller, p(0, 0)));
        assertTrue(offences(teller, p(0, 0)) > offences(teller, p(0, -60)));
    }

    @Test
    void aTastelessListenerIsNeverOffended() {
        assertEquals(0, offences(p(-100, 0, Quirk.TASTELESS), p(-100, 100, Quirk.TASTELESS)));
    }

    @Test
    void aFunnyTellerGetsAwayWithMore() {
        Personality neutral = p(0, 0);
        assertEquals(50, offences(p(0, 0, Quirk.TASTELESS), neutral));
        assertEquals(25, offences(p(100, 0, Quirk.TASTELESS), neutral));
        assertTrue(offences(p(0, 0), p(100, 0)) < offences(p(0, 0), neutral), "the listener's own humour helps too");
    }

    @Test
    void humourMakesJokesLand() {
        assertEquals(Outcome.LANDED, react(p(0, 0), p(0, 0), false, 60, 1));
        assertEquals(Outcome.FLOPPED, react(p(0, 0), p(0, 0), false, 59, 1));
        assertEquals(Outcome.LANDED, react(p(100, 0), p(0, 0), false, 10, 1));
    }

    @Test
    void onlyTastelessTellersTellCrudeJokes() {
        Colonist plain = utopian("Al", p(0, 0)), crass = utopian("Cy", p(0, 0, Quirk.TASTELESS)), other = utopian("Bea", p(0, 0));
        Random rng = new Random(3);
        int crude = 0;
        for (int i = 0; i < 200; i++) {
            assertFalse(new JokeAction(plain, other, rng).isCrude());
            if (new JokeAction(crass, other, rng).isCrude()) crude++;
        }
        assertTrue(crude > 60 && crude < 140, "about half: " + crude);
    }

    @Test
    void aJokeChangesHowTheyFeel() {
        Colonist teller = utopian("Al", p(100, 0)), listener = utopian("Bea", p(100, -100));
        JokeAction joke = new JokeAction(teller, listener);
        assertTrue(joke.claim(0));
        while (!joke.tick()) { }
        // quality ≥ 1 + 50 + 25: always lands
        assertEquals(Outcome.LANDED, joke.getOutcome());
        assertEquals(JokeAction.LANDED_GAIN, listener.getRelationships().get(teller).getValue(RelationshipType.PLATONIC));
        assertEquals("told Bea a joke (it landed)", joke.timelineText());
    }

    private static Colonist utopian(String name, Personality p) {
        return new Colonist(null, name, ProfessionRegistry.get("Unemployed"), 30, 1000, 1, 'F', p);
    }
}
