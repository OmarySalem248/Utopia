package game.engine.colonist.mood;

import game.engine.Game;
import game.engine.actions.interactions.ArgueAction;
import game.engine.actions.interactions.InteractAction;
import game.engine.buildings.dwelling.House;
import game.engine.colonist.ActionManager;
import game.engine.colonist.Colonist;
import game.engine.colonist.ColonistAvatar;
import game.engine.colonist.mind.Ref;
import game.engine.colonist.topics.TopicCategory;
import game.engine.colonist.topics.experience.BodyExperience;
import game.engine.colonist.topics.experience.Experience;
import game.engine.colonist.topics.experience.HomeExperience;
import game.engine.colonist.topics.experience.SocialExperience;
import game.engine.relationships.Relationship;
import game.engine.relationships.RelationshipType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** What happens to a Utopian reaches their mood, on their own next tick. */
class MoodExperienceTest {

    private final Game game = new Game();
    private final ActionManager a = am(0), b = am(1);

    private ActionManager am(int i) {
        ColonistAvatar avatar = game.getMap().getAvatars().get(i);
        return avatar.getActionManager();
    }

    private static List<Experience> heard(ActionManager am) {
        List<Experience> out = new ArrayList<>();
        am.events().subscribeAll(out::add);
        return out;
    }

    private static void finish(InteractAction action) {
        while (!action.tick()) { /* runs its course */ }
    }

    @Test
    void anArgumentAngersBothSidesOnTheirOwnNextTick() {
        finish(new ArgueAction(a.getColonist(), b.getColonist()));
        assertEquals(0, b.getColonist().getMood().level(Emotion.ANGER), "not before their own tick");
        game.getClock().tickOnce();
        for (ActionManager[] pair : new ActionManager[][]{{a, b}, {b, a}}) {
            Ref other = Ref.utopian(pair[1].getColonist());
            assertTrue(pair[0].getColonist().getMood().level(Emotion.ANGER) > 0);
            assertFalse(pair[0].getMind().about(other).moodlets().isEmpty(), "the mind ties it to who it was with");
        }
    }

    @Test
    void newBondsAreRaisedOnceForTheSideThatFeelsThem() {
        List<Experience> mine = heard(a), theirs = heard(b);
        Relationship rel = a.getColonist().getRelationships().get(b.getColonist());
        rel.setValue(RelationshipType.PLATONIC, Relationship.NEMESIS + 1);
        finish(new ArgueAction(a.getColonist(), b.getColonist())); // at least -1 more
        finish(new ArgueAction(a.getColonist(), b.getColonist()));
        game.getClock().tickOnce();
        assertEquals(1, mine.stream().filter(e -> e instanceof SocialExperience.BondChanged(var o, var now)
                && now == SocialExperience.Bond.NEMESIS).count());
        assertTrue(theirs.stream().noneMatch(e -> e instanceof SocialExperience.BondChanged));
    }

    @Test
    void movingStraightToAnotherHomeIsNotLosingOne() {
        Colonist c = a.getColonist();
        List<Experience> heard = heard(a);
        new House().addResident(c);
        game.getClock().tickOnce();
        assertTrue(heard.contains(new HomeExperience.MovedIn()));
        assertFalse(heard.contains(new HomeExperience.LostHome()));
        assertTrue(c.getMood().level(Emotion.JOY) > 0);

        c.moveOut();
        game.getClock().tickOnce();
        assertTrue(heard.contains(new HomeExperience.LostHome()));
        assertTrue(c.getMood().level(Emotion.SADNESS) > 0);
        assertFalse(a.getMind().about(Ref.category(TopicCategory.HOME)).moodlets().isEmpty());
    }

    @Test
    void movingInWhereTheyAlreadyLiveIsNoNews() {
        List<Experience> heard = heard(a);
        a.getColonist().getDwelling().addResident(a.getColonist());
        game.getClock().tickOnce();
        assertFalse(heard.contains(new HomeExperience.MovedIn()));
    }

    @Test
    void hungerAndBeingAloneWearThemDown() {
        a.experience(new BodyExperience.WentHungry(BodyExperience.Hunger.STARVING));
        b.experience(new BodyExperience.Lonely());
        game.getClock().tickOnce();
        assertTrue(a.getColonist().getMood().level(Emotion.FEAR) > 0);
        assertTrue(b.getColonist().getMood().level(Emotion.SADNESS) > 0);
        assertTrue(a.getColonist().getMood().overall() < Mood.NEUTRAL);
    }
}
