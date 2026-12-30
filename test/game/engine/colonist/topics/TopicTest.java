package game.engine.colonist.topics;

import game.engine.actions.interactions.ChitChatAction;
import game.engine.buildings.BuildingType;
import game.engine.colonist.Colonist;
import game.engine.colonist.career.profession.ProfessionRegistry;
import game.engine.colonist.personality.Personality;
import game.engine.colonist.personality.PersonalityTraits;
import game.engine.inventory.items.consumable.food.Utopiberry;
import game.engine.map.tiles.BuildingSnapshot;
import game.engine.map.tiles.Coords;
import game.engine.relationships.Relationship;
import game.engine.relationships.RelationshipType;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class TopicTest {

    /** Rolls that never turn a disagreement into an argument. */
    private static final java.util.random.RandomGenerator CALM = new java.util.Random() {
        @Override public double nextDouble() { return 0.999; }
    };

    private static Colonist utopian(String name) {
        return new Colonist(null, name, ProfessionRegistry.get("Unemployed"), 30, 1000, 1, 'F',
                new Personality(Map.of(PersonalityTraits.FRIENDLINESS, 0)));
    }

    private static Subject park(int id, int col, long tick) {
        return Subject.of(new BuildingSnapshot("Park", BuildingType.SOCIAL, id, new Coords(col, 3), tick));
    }

    private static Topic topic(Subject s, int opinion, int potency, long tick) {
        return new Topic(s, s.name(), 0, 80, opinion, potency, tick);
    }

    private static Relationship rel(Colonist owner, Colonist other) {
        Relationship r = new Relationship(owner, other, "None");
        owner.getRelationships().addRelationship(r);
        return r;
    }

    @Test
    void twoUtopiansSnapshotsOfTheSameParkAreTheSameSubject() {
        // Seen at different times, remembered in different places: still Park #12
        assertEquals(park(12, 4, 100), park(12, 9, 5000));
        assertEquals(park(12, 4, 100).hashCode(), park(12, 9, 5000).hashCode());
        assertNotEquals(park(12, 4, 100), park(13, 4, 100));
        assertNotEquals(park(12, 4, 100), Subject.of(TopicCategory.WORK));
    }

    @Test
    void lovingAndHatingTheSameParkCostsPlatonicValue() {
        Colonist a = utopian("A"), b = utopian("B");
        Relationship ab = rel(a, b), ba = rel(b, a);
        // Below the argument gap, so only the 10% applies
        a.getTopics().add(topic(park(12, 4, 0), 40, 50, 0), 0);
        b.getTopics().add(topic(park(12, 9, 0), -30, 10, 0), 0);

        TopicExchange.Result r = TopicExchange.discuss(a, b, ab, ba, a.getTopics().get(park(12, 0, 0)), 1);

        assertTrue(r.listenerKnew());
        assertFalse(r.argued());
        assertEquals(70, r.opinionGap());
        assertEquals(-7, ab.getValue(RelationshipType.PLATONIC)); // 10% of the gap
        assertEquals(-7, ba.getValue(RelationshipType.PLATONIC));
    }

    @Test
    void aDifferentParkIsNotADisagreement() {
        Colonist a = utopian("A"), b = utopian("B");
        Relationship ab = rel(a, b), ba = rel(b, a);
        a.getTopics().add(topic(park(12, 4, 0), 100, 50, 0), 0);
        b.getTopics().add(topic(park(13, 4, 0), -100, 10, 0), 0);

        TopicExchange.Result r = TopicExchange.discuss(a, b, ab, ba, a.getTopics().get(park(12, 0, 0)), 1);

        assertFalse(r.listenerKnew());
        assertEquals(0, ab.getValue(RelationshipType.PLATONIC));
        // B has now heard of Park #12: a new topic with the hearing potency and B's own starting view (A is a
        // stranger and neither has settled in, so A's view doesn't rub off)
        Topic heard = b.getTopics().get(park(12, 0, 0));
        assertNotNull(heard);
        assertEquals(Topic.Source.HEARD.startPotency(), heard.potencyAt(1));
        assertEquals(TopicDefaults.opinion(park(12, 0, 0), b.getId()), heard.getOpinion());
        assertEquals(80, heard.getPleasantness()); // universal: carried over from the speaker's topic
    }

    @Test
    void closeOpinionsBond() {
        Colonist a = utopian("A"), b = utopian("B");
        Relationship ab = rel(a, b), ba = rel(b, a);
        Subject work = Subject.of(TopicCategory.WORK);
        a.getTopics().add(topic(work, -80, 50, 0), 0);
        b.getTopics().add(topic(work, -75, 50, 0), 0);

        TopicExchange.discuss(a, b, ab, ba, a.getTopics().get(work), 1);

        // Bonding over hating work: gap 5 costs nothing (10% rounds down) and they gain the bonus
        assertEquals(TopicExchange.AGREEMENT_BONUS, ab.getValue(RelationshipType.PLATONIC));
        assertEquals(TopicExchange.AGREEMENT_BONUS, ba.getValue(RelationshipType.PLATONIC));
    }

    @Test
    void aLikedSpeakersViewRubsOff() {
        Colonist a = utopian("A"), b = utopian("B");
        Relationship ab = rel(a, b), ba = rel(b, a);
        Subject work = Subject.of(TopicCategory.WORK);
        a.getTopics().add(topic(work, 100, 50, 0), 0);
        b.getTopics().add(topic(work, 0, 50, 0), 0);
        ba.setValue(RelationshipType.PLATONIC, 100); // B adores A (and so is settled): LIKING_PULL of the gap

        TopicExchange.discuss(a, b, ab, ba, a.getTopics().get(work), 1, CALM);
        assertEquals((int) Math.round(100 * TopicExchange.LIKING_PULL), b.getTopics().get(work).getOpinion());
        assertEquals(100, a.getTopics().get(work).getOpinion(), "the speaker's view doesn't move");
    }

    @Test
    void someoneDislikedDoesNotPersuadeASettledUtopian() {
        Colonist a = utopian("A"), b = utopian("B"), friend = utopian("F");
        Relationship ab = rel(a, b), ba = rel(b, a);
        rel(b, friend).setValue(RelationshipType.PLATONIC, 50); // B has settled in
        Subject work = Subject.of(TopicCategory.WORK);
        a.getTopics().add(topic(work, 60, 50, 0), 0);
        b.getTopics().add(topic(work, 0, 50, 0), 0);
        ba.setValue(RelationshipType.PLATONIC, -40);

        TopicExchange.discuss(a, b, ab, ba, a.getTopics().get(work), 1, CALM);
        assertEquals(0, b.getTopics().get(work).getOpinion());
    }

    @Test
    void aNewcomerTakesOnASettledUtopiansViewsEvenAsStrangers() {
        Colonist a = utopian("A"), b = utopian("B"), friend = utopian("F");
        Relationship ab = rel(a, b), ba = rel(b, a);
        Subject work = Subject.of(TopicCategory.WORK);
        a.getTopics().add(topic(work, -100, 50, 0), 0);
        b.getTopics().add(topic(work, 0, 50, 0), 0);

        TopicExchange.discuss(a, b, ab, ba, a.getTopics().get(work), 1, CALM);
        assertEquals(0, b.getTopics().get(work).getOpinion(), "neither has settled in: founders keep their views");

        rel(a, friend).setValue(RelationshipType.PLATONIC, 50); // A has settled in; B, a stranger to all, hasn't
        TopicExchange.discuss(a, b, ab, ba, a.getTopics().get(work), 2, CALM);
        assertEquals(-10, b.getTopics().get(work).getOpinion());
    }

    @Test
    void discussingMakesItATopicInBothRelationships() {
        Colonist a = utopian("A"), b = utopian("B");
        Relationship ab = rel(a, b), ba = rel(b, a);
        Subject p = park(12, 4, 0);
        a.getTopics().add(topic(p, 60, 50, 0), 0);

        TopicExchange.discuss(a, b, ab, ba, a.getTopics().get(p), 1);

        assertTrue(ab.hasDiscussed(p));
        assertTrue(ba.hasDiscussed(p));
        assertEquals(60, ab.getTopics().get(p).getOpinion());
    }

    @Test
    void potencyFallsOneEveryTenTicksAndReignitingRaisesIt() {
        TopicMemory memory = new TopicMemory();
        Subject p = park(12, 4, 0);
        memory.experience(p, Topic.Source.DID, 0);
        assertEquals(50, memory.get(p).potencyAt(0));
        assertEquals(50, memory.get(p).potencyAt(9));
        assertEquals(49, memory.get(p).potencyAt(10));
        assertEquals(20, memory.get(p).potencyAt(300));
        assertEquals(1, memory.activeTopics(499, t -> true).size());
        assertEquals(0, memory.get(p).potencyAt(500));
        assertTrue(memory.activeTopics(500, t -> true).isEmpty(), "spent topics are not conversation pieces");
        assertNotNull(memory.get(p), "but they stay in memory");

        memory.experience(p, Topic.Source.SAW, 500);
        assertEquals(5, memory.get(p).potencyAt(500));
        assertEquals(1, memory.activeTopics(500, t -> true).size());
    }

    @Test
    void reignitingDoesNotPauseTheDecay() {
        TopicMemory memory = new TopicMemory();
        Subject p = park(12, 4, 0);
        memory.experience(p, Topic.Source.DID, 0);
        memory.experience(p, Topic.Source.DID, 15); // 49 + 10, five ticks into the next 10
        assertEquals(59, memory.get(p).potencyAt(15));
        assertEquals(58, memory.get(p).potencyAt(20));
    }

    @Test
    void aFullMemoryOnlyTakesVeryPotentNewTopics() {
        TopicMemory memory = new TopicMemory();
        for (int i = 0; i < 20; i++) memory.add(topic(park(i, 0, 0), 0, 100, 0), 0);
        assertEquals(TopicMemory.POTENCY_LIMIT, memory.totalPotency(0));

        assertNull(memory.add(topic(park(100, 0, 0), 0, 50, 0), 0));
        assertNotNull(memory.add(topic(park(101, 0, 0), 0, 100, 0), 0));
        assertEquals(21, memory.size(), "nothing is dropped to make room");
    }

    @Test
    void newTopicsComeBeforeOnesAlreadyDiscussed() {
        Colonist a = utopian("A"), b = utopian("B");
        Relationship ab = rel(a, b), ba = rel(b, a);
        Subject old = park(1, 0, 0), fresh = park(2, 0, 0);
        a.getTopics().add(topic(old, 0, 100, 0), 0);
        a.getTopics().add(topic(fresh, 0, 1, 0), 0);
        TopicExchange.discuss(a, b, ab, ba, a.getTopics().get(old), 0);

        Random rng = new Random(1);
        for (int i = 0; i < 50; i++) assertEquals(fresh, TopicExchange.choose(a, ab, 0, rng).getSubject());
    }

    @Test
    void discussedTopicsAreUsedWhenThereIsNothingNew() {
        Colonist a = utopian("A"), b = utopian("B");
        Relationship ab = rel(a, b), ba = rel(b, a);
        Subject p = park(1, 0, 0);
        a.getTopics().add(topic(p, 0, 50, 0), 0);
        TopicExchange.discuss(a, b, ab, ba, a.getTopics().get(p), 0);

        assertEquals(p, TopicExchange.choose(a, ab, 1, new Random(1)).getSubject());
    }

    @Test
    void privateTopicsNeedACloseRelationship() {
        Colonist a = utopian("A"), b = utopian("B");
        Relationship ab = rel(a, b);
        Subject p = park(1, 0, 0);
        a.getTopics().add(new Topic(p, "Park", 40, 0, 0, 50, 0), 0);

        assertNull(TopicExchange.choose(a, ab, 0, new Random(1)));
        ab.setValue(RelationshipType.PLATONIC, 40);
        assertEquals(p, TopicExchange.choose(a, ab, 0, new Random(1)).getSubject());
    }

    @Test
    void aChatIsAboutATopicAndDisagreementShowsInTheRelationship() {
        Colonist a = utopian("A"), b = utopian("B");
        a.getTopics().add(topic(park(12, 4, 0), 100, 50, 0), 0);
        b.getTopics().add(topic(park(12, 9, 0), -100, 50, 0), 0);
        ChitChatAction chat = new ChitChatAction(a, b);

        assertTrue(chat.claim(0));
        assertEquals(park(12, 0, 0), chat.getTopic().getSubject());
        int ticks = 0;
        while (!chat.tick()) ticks++;

        assertEquals(200, chat.getTopicResult().opinionGap());
        // As far apart as can be (and average patience): it always turns into an argument
        assertTrue(chat.getTopicResult().argued());
        // ChitChat's +1 a tick, less the 20 for disagreeing and 5 for arguing
        assertEquals(ticks + 1 - 20 - TopicExchange.ARGUMENT_PLATONIC_LOSS,
                a.getRelationships().get(b).getValue(RelationshipType.PLATONIC));
        assertTrue(chat.timelineText().startsWith("argued with B"));
        assertTrue(chat.timelineText().endsWith("about Park"));
    }

    @Test
    void everyonesUtopiberriesAreTheSameSubject() {
        assertEquals(Subject.of(new Utopiberry()), Subject.of(new Utopiberry()));
        assertNotEquals(Subject.of(new Utopiberry()), Subject.of(TopicCategory.WORK));
    }

    @Test
    void beingBroughtUpStallsDecayForBothWhoKnewIt() {
        Colonist a = utopian("A"), b = utopian("B");
        Relationship ab = rel(a, b), ba = rel(b, a);
        Subject berries = Subject.of(new Utopiberry());
        a.getTopics().add(topic(berries, 50, 50, 0), 0);
        b.getTopics().add(topic(berries, 50, 30, 0), 0);

        TopicExchange.discuss(a, b, ab, ba, a.getTopics().get(berries), 100); // A at 40, B at 20 (+1 heard)
        Topic mine = a.getTopics().get(berries), theirs = b.getTopics().get(berries);
        assertEquals(40, mine.potencyAt(100));
        assertEquals(21, theirs.potencyAt(100));
        // Held for STALL_TICKS, then decaying again
        assertEquals(40, mine.potencyAt(100 + Topic.STALL_TICKS));
        assertEquals(39, mine.potencyAt(100 + Topic.STALL_TICKS + Topic.DECAY_INTERVAL));
        assertEquals(21, theirs.potencyAt(100 + Topic.STALL_TICKS));
        // Still active until it runs out from the later point
        assertEquals(1, a.getTopics().activeTopics(100 + Topic.STALL_TICKS + 39 * Topic.DECAY_INTERVAL, t -> true).size());
    }

    @Test
    void reignitingDuringAStallKeepsTheStall() {
        TopicMemory memory = new TopicMemory();
        Subject p = park(12, 4, 0);
        memory.experience(p, Topic.Source.DID, 0);
        memory.stall(p, 0);
        memory.experience(p, Topic.Source.DID, 30);
        assertEquals(60, memory.get(p).potencyAt(Topic.STALL_TICKS));
        assertEquals(59, memory.get(p).potencyAt(Topic.STALL_TICKS + Topic.DECAY_INTERVAL));
    }
}
