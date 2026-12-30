package game.engine.colonist.mood;

import game.engine.actions.interactions.ArgueAction;
import game.engine.actions.interactions.FlirtAction;
import game.engine.actions.interactions.JokeAction;
import game.engine.buildings.recreation.Cafe;
import game.engine.colonist.Colonist;
import game.engine.colonist.FoodPreference;
import game.engine.colonist.career.profession.ProfessionRegistry;
import game.engine.colonist.personality.Personality;
import game.engine.colonist.topics.Subject;
import game.engine.colonist.topics.Topic;
import game.engine.colonist.topics.TopicCategory;
import game.engine.colonist.topics.TopicExchange;
import game.engine.inventory.items.Item;
import game.engine.inventory.items.consumable.food.Muffin;
import game.engine.inventory.items.consumable.food.Smoothie;
import game.engine.inventory.items.consumable.food.Utopiberry;
import game.engine.relationships.Relationship;
import game.engine.relationships.RelationshipType;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

/** What mood changes about how they act. */
class MoodEffectsTest {

    private static Colonist utopian(char sex) {
        return new Colonist(null, "U", ProfessionRegistry.get("Unemployed"), 30, 1000, 1, sex, new Personality());
    }

    /** Exactly this much of one emotion. */
    private static void feel(Colonist c, Emotion e, int level) {
        // Two causes, since one moodlet stops at its cap
        c.getMood().add(Subject.of(TopicCategory.WORK), MoodletKind.STARVING_TO_DEATH, Map.of(e, level / 2.0), 0);
        c.getMood().add(Subject.of(TopicCategory.HOME), MoodletKind.STARVING_TO_DEATH, Map.of(e, level / 2.0), 0);
        assertEquals(level, c.getMood().level(e));
    }

    private static int timesInThousand(Predicate<Random> happens) {
        Random rng = new Random(7);
        int n = 0;
        for (int i = 0; i < 1000; i++) if (happens.test(rng)) n++;
        return n;
    }

    private static void think(Colonist c, Item food, int opinion) {
        c.getTopics().add(new Topic(Subject.of(food), food.getName(), 0, 0, opinion, 50, 0), 0);
    }

    @Test
    void neutralWorkIsExactlyOneUnitATick() {
        Colonist c = utopian('F');
        Random rng = new Random(1);
        for (int i = 0; i < 1000; i++) assertEquals(1, c.workUnits(rng));
    }

    @Test
    void miseryCostsUpToAFifthOfWorkAndDelightAddsUpToATenth() {
        Colonist sad = utopian('F'), happy = utopian('F');
        feel(sad, Emotion.SADNESS, 100);
        feel(happy, Emotion.JOY, 100);
        Random rng = new Random(1);
        int slow = 0, fast = 0;
        for (int i = 0; i < 10_000; i++) {
            slow += sad.workUnits(rng);
            fast += happy.workUnits(rng);
        }
        assertEquals(8000, slow, 200);
        assertEquals(11_000, fast, 200);
    }

    @Test
    void disgustMakesThemRefuseWhatTheyDislikeUntilFamished() {
        Colonist c = utopian('F');
        Item muffin = new Muffin(), smoothie = new Smoothie();
        think(c, muffin, -60);
        c.modHunger(40); // hungry, not famished
        assertFalse(FoodPreference.refuses(c, muffin), "disliked, but they'll eat it");
        feel(c, Emotion.DISGUST, 80);
        assertTrue(FoodPreference.refuses(c, muffin));
        assertFalse(FoodPreference.refuses(c, smoothie), "no quarrel with a smoothie");

        Cafe cafe = new Cafe();
        c.getWallet().add(100, "test");
        cafe.getInv().add(new Utopiberry(), 20);
        assertInstanceOf(Smoothie.class, cafe.chooseFor(c));
        assertFalse(cafe.refusesMenu(c));
        think(c, smoothie, -60);
        assertNull(cafe.chooseFor(c));
        assertTrue(cafe.refusesMenu(c));

        c.modHunger(20); // famished: anything will do
        assertFalse(FoodPreference.refuses(c, muffin));
        assertNotNull(cafe.chooseFor(c));
    }

    @Test
    void withoutDisgustNothingIsRefused() {
        Colonist c = utopian('F');
        think(c, new Muffin(), -100);
        assertFalse(FoodPreference.refuses(c, new Muffin()));
    }

    @Test
    void angerPicksFightsWithPeopleTheyMerelyDontLike() {
        Colonist me = utopian('F'), them = utopian('F');
        Relationship rel = me.getRelationships().getOrCreate(them);
        rel.setValue(RelationshipType.PLATONIC, -5);
        assertEquals(0, timesInThousand(r -> ArgueAction.wantsToArgue(me, them, r)));
        double calm = TopicExchange.argumentChance(140, me, them);
        feel(me, Emotion.ANGER, 90);
        assertTrue(timesInThousand(r -> ArgueAction.wantsToArgue(me, them, r)) > 500);
        assertTrue(TopicExchange.argumentChance(140, me, them) > calm);
        rel.setValue(RelationshipType.PLATONIC, 30);
        assertEquals(0, timesInThousand(r -> ArgueAction.wantsToArgue(me, them, r)), "not with people they like");
    }

    @Test
    void joyBringsJokesAndSadnessFewerFlirts() {
        Colonist plain = utopian('F'), happy = utopian('F'), sad = utopian('F'), him = utopian('M');
        for (Colonist c : new Colonist[]{plain, sad}) c.togglesexuality('S');
        feel(happy, Emotion.JOY, 100);
        feel(sad, Emotion.SADNESS, 80);
        assertTrue(timesInThousand(r -> JokeAction.wantsToJoke(happy, r)) > timesInThousand(r -> JokeAction.wantsToJoke(plain, r)) + 100);
        assertTrue(timesInThousand(r -> FlirtAction.wantsToFlirt(sad, him, r)) < timesInThousand(r -> FlirtAction.wantsToFlirt(plain, him, r)) - 100);
    }
}
