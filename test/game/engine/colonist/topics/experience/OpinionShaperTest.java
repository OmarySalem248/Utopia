package game.engine.colonist.topics.experience;

import game.engine.Game;
import game.engine.actions.interactions.ArgueAction;
import game.engine.buildings.BuildingType;
import game.engine.colonist.Colonist;
import game.engine.colonist.ColonistAvatar;
import game.engine.colonist.ColonistTaste;
import game.engine.colonist.career.profession.ProfessionRegistry;
import game.engine.colonist.personality.Personality;
import game.engine.colonist.topics.Subject;
import game.engine.colonist.topics.Topic;
import game.engine.colonist.topics.TopicCategory;
import game.engine.colonist.topics.TopicDefaults;
import game.engine.colonist.topics.TopicExchange;
import game.engine.colonist.topics.TopicMemory;
import game.engine.colonist.personality.PersonalityTraits;
import game.engine.inventory.items.consumable.food.Flavour;
import game.engine.inventory.items.consumable.food.Muffin;
import game.engine.map.tiles.BuildingSnapshot;
import game.engine.map.tiles.Coords;
import game.engine.relationships.Relationship;
import game.engine.relationships.RelationshipType;
import game.engine.time.GameTime;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** Experiences shaping opinions (OpinionShaper), and friction: arguments and their limits. */
class OpinionShaperTest {

    private static Colonist utopian(String name, Map<PersonalityTraits, Integer> traits) {
        return new Colonist(null, name, ProfessionRegistry.get("Unemployed"), 30, 1000, 1, 'F', new Personality(traits));
    }

    private static Colonist utopian(String name) { return utopian(name, Map.of(PersonalityTraits.FRIENDLINESS, 0)); }

    private static BuildingSnapshot park() {
        return new BuildingSnapshot("Park", BuildingType.SOCIAL, 12, new Coords(4, 3), 0);
    }

    private static Relationship rel(Colonist owner, Colonist other) {
        Relationship r = new Relationship(owner, other, "None");
        owner.getRelationships().addRelationship(r);
        return r;
    }

    private static int opinion(TopicMemory topics, Subject s) { return topics.get(s).getOpinion(); }

    @Test
    void aSweetToothGrowsToLoveMuffinsAndASweetHaterGoesOffThem() {
        ColonistTaste lover = new ColonistTaste(Map.of(Flavour.SWEETNESS, 100));
        ColonistTaste hater = new ColonistTaste(Map.of(Flavour.SWEETNESS, -100));
        TopicMemory mine = new TopicMemory(1), theirs = new TopicMemory(2);
        Subject muffin = Subject.of(new Muffin());
        for (int meal = 0; meal < 3; meal++) {
            OpinionShaper.react(new FoodExperience.Ate(new Muffin()), mine, lover, null, meal);
            OpinionShaper.react(new FoodExperience.Ate(new Muffin()), theirs, hater, null, meal);
        }
        // Food starts at 0 for everyone; muffins are all sweetness, so 100/10 a meal either way
        assertEquals(30, opinion(mine, muffin));
        assertEquals(-30, opinion(theirs, muffin));
        assertEquals(0, OpinionShaper.react(new FoodExperience.Ate(new Muffin()), new TopicMemory(3),
                ColonistTaste.neutral(), null, 0).getOpinion());
    }

    @Test
    void aBusyParkPleasesExtrovertsAndPutsIntrovertsOff() {
        assertEquals(OpinionShaper.VISIT_SWING, OpinionShaper.visitReaction(4, 100));
        assertEquals(-OpinionShaper.VISIT_SWING, OpinionShaper.visitReaction(4, -100));
        assertEquals(OpinionShaper.VISIT_SWING, OpinionShaper.visitReaction(0, -100));
        assertEquals(-OpinionShaper.VISIT_SWING, OpinionShaper.visitReaction(0, 100));
        assertEquals(OpinionShaper.VISIT_SWING, OpinionShaper.visitReaction(2, 0)); // half full suits the middle

        Personality introvert = new Personality(Map.of(PersonalityTraits.EXTROVERSION, -100));
        TopicMemory topics = new TopicMemory(); // no leaning: starts at the park's base
        Subject s = Subject.of(park());
        int base = TopicDefaults.baseOpinion(s);
        OpinionShaper.react(new VenueExperience.Visited(park(), 4), topics, ColonistTaste.neutral(), introvert, 0);
        assertEquals(base - OpinionShaper.VISIT_SWING, opinion(topics, s));
    }

    @Test
    void beingServedOrNotAndPayOrNoPayMoveOpinions() {
        TopicMemory topics = new TopicMemory();
        Subject cafe = Subject.of(park());
        int base = TopicDefaults.baseOpinion(cafe);
        OpinionShaper.react(new VenueExperience.OrderOutcome(park(), false), topics, ColonistTaste.neutral(), null, 0);
        assertEquals(base + OpinionShaper.UNSERVED, opinion(topics, cafe));
        OpinionShaper.react(new VenueExperience.OrderOutcome(park(), true), topics, ColonistTaste.neutral(), null, 1);
        assertEquals(base + OpinionShaper.UNSERVED + OpinionShaper.SERVED, opinion(topics, cafe));

        Subject work = Subject.of(TopicCategory.WORK);
        int workBase = TopicDefaults.baseOpinion(work);
        OpinionShaper.react(new WorkExperience.WorkedHour(false), topics, ColonistTaste.neutral(), null, 2);
        OpinionShaper.react(new WorkExperience.WorkedHour(false), topics, ColonistTaste.neutral(), null, 3);
        assertEquals(workBase + 2 * OpinionShaper.UNPAID_HOUR, opinion(topics, work));
    }

    @Test
    void startingOpinionsLeanDifferentlyButStayTheSamePerUtopian() {
        Subject s = Subject.of(park());
        int base = TopicDefaults.baseOpinion(s);
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int id = 0; id < 20; id++) {
            int o = TopicDefaults.opinion(s, id);
            assertEquals(o, TopicDefaults.opinion(s, id), "stable");
            assertTrue(Math.abs(o - base) <= TopicDefaults.LEANING_SPREAD);
            seen.add(o);
        }
        assertTrue(seen.size() > 5, "Utopians don't all start the same");
        assertEquals(base, TopicDefaults.opinion(s, -1));
        assertEquals(0, TopicDefaults.opinion(Subject.of(new Muffin()), 7), "food is built by tasting it");
    }

    @Test
    void anExperienceFromAnotherThreadIsAppliedOnTheUtopiansNextTick() throws Exception {
        Game game = new Game();
        ColonistAvatar av = game.getMap().getAvatars().getFirst();
        Colonist c = av.getColonist();
        Subject work = Subject.of(TopicCategory.WORK);
        Thread payroll = new Thread(c::recordUnpaidHour);
        payroll.start();
        payroll.join();
        assertNull(c.getTopics().get(work), "queued, not applied off-thread");

        GameTime time = new GameTime(0, 12, 3, 3, 50_000);
        av.getStatus().update(time);
        av.tick(time);
        Topic t = c.getTopics().get(work);
        assertNotNull(t);
        assertEquals(TopicDefaults.opinion(work, c.getId()) + OpinionShaper.UNPAID_HOUR, t.getOpinion());
    }

    @Test
    void impatientPairsArgueMoreAndArgumentsCostPlatonic() {
        Colonist calm1 = utopian("C1", Map.of(PersonalityTraits.PATIENCE, 100));
        Colonist calm2 = utopian("C2", Map.of(PersonalityTraits.PATIENCE, 100));
        Colonist hot1 = utopian("H1", Map.of(PersonalityTraits.PATIENCE, -100));
        Colonist hot2 = utopian("H2", Map.of(PersonalityTraits.PATIENCE, -100));
        assertEquals(0, TopicExchange.argumentChance(79, hot1, hot2));
        assertTrue(TopicExchange.argumentChance(140, hot1, hot2) > TopicExchange.argumentChance(140, calm1, calm2));

        Colonist a = utopian("A"), b = utopian("B");
        Relationship ab = rel(a, b), ba = rel(b, a);
        Subject s = Subject.of(park());
        a.getTopics().add(new Topic(s, "Park", 0, 80, 90, 50, 0), 0);
        b.getTopics().add(new Topic(s, "Park", 0, 80, -90, 50, 0), 0);
        TopicExchange.Result r = TopicExchange.discuss(a, b, ab, ba, a.getTopics().get(s), 1, new Random(1));
        assertTrue(r.argued()); // gap 180, average patience: chance 100/120, and Random(1) rolls under it
        assertEquals(-(18 + TopicExchange.ARGUMENT_PLATONIC_LOSS), ab.getValue(RelationshipType.PLATONIC));
        // Both dig in
        assertEquals(90 + TopicExchange.DIG_IN, a.getTopics().get(s).getOpinion());
        assertEquals(-90 - TopicExchange.DIG_IN, b.getTopics().get(s).getOpinion());
    }

    @Test
    void enemiesArgueAboutWhatTheyDisagreeOnMost() {
        Colonist a = utopian("A"), b = utopian("B");
        Relationship ab = rel(a, b);
        rel(b, a);
        assertFalse(ArgueAction.wantsToArgue(a, b, new Random(1)), "not while they get on");
        ab.setValue(RelationshipType.PLATONIC, -60);
        Subject park = Subject.of(park()), work = Subject.of(TopicCategory.WORK);
        a.getTopics().add(new Topic(park, "Park", 0, 80, 50, 50, 0), 0);
        b.getTopics().add(new Topic(park, "Park", 0, 80, 40, 50, 0), 0);
        a.getTopics().add(new Topic(work, "Work", 0, 0, 60, 10, 0), 0);
        b.getTopics().add(new Topic(work, "Work", 0, 0, -60, 10, 0), 0);

        ArgueAction fight = new ArgueAction(a, b);
        assertTrue(fight.claim(0));
        assertEquals(work, fight.getTopic().getSubject(), "the widest gap, not the most potent");
        int before = ab.getValue(RelationshipType.PLATONIC);
        while (!fight.tick()) {}
        assertTrue(ab.getValue(RelationshipType.PLATONIC) < before);
        assertTrue(fight.timelineText().startsWith("argued with B"));
    }

    @Test
    void relationshipValuesStayInRangeAndNemesesAreReachable() {
        Colonist a = utopian("A"), b = utopian("B");
        Relationship ab = rel(a, b);
        rel(b, a);
        ab.adjustValue(RelationshipType.PLATONIC, -60);
        assertEquals("Enemies", ab.getTypeAdv(RelationshipType.PLATONIC));
        ab.adjustValue(RelationshipType.PLATONIC, -500);
        assertEquals(-100, ab.getValue(RelationshipType.PLATONIC));
        assertEquals("Nemisis", ab.getTypeAdv(RelationshipType.PLATONIC));
        ab.adjustValue(RelationshipType.PLATONIC, 1000);
        assertEquals(100, ab.getValue(RelationshipType.PLATONIC));
    }

    @Test
    void thePlatonicLabelFollowsTheValueBackDown() {
        Colonist a = utopian("A"), b = utopian("B");
        Relationship ab = rel(a, b);
        rel(b, a);
        ab.adjustValue(RelationshipType.PLATONIC, -60);
        assertEquals("Enemies", ab.getType());
        ab.adjustValue(RelationshipType.PLATONIC, 100); // back to +40: no longer enemies, not yet friends
        assertEquals("None", ab.getType());
        ab.adjustValue(RelationshipType.PLATONIC, 20);
        assertEquals("Friends", ab.getType());
        ab.adjustValue(RelationshipType.PLATONIC, -15);
        assertEquals("None", ab.getType());
    }
}
