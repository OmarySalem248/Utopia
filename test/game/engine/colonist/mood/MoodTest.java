package game.engine.colonist.mood;

import game.engine.colonist.mind.Ref;
import game.engine.colonist.personality.Personality;
import game.engine.colonist.personality.PersonalityTraits;
import game.engine.colonist.topics.Subject;
import game.engine.colonist.topics.TopicCategory;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static game.engine.colonist.mood.Emotion.*;
import static org.junit.jupiter.api.Assertions.*;

class MoodTest {

    private static final Subject WORK = Subject.of(TopicCategory.WORK);
    private static final Subject HOME = Subject.of(TopicCategory.HOME);
    private static final MoodletKind UNPAID = MoodletKind.UNPAID; // capped at 60

    @Test
    void startsNeutralAndContent() {
        Mood mood = new Mood();
        assertEquals(Mood.NEUTRAL, mood.overall());
        assertNull(mood.dominant());
        assertEquals("Content", mood.describe());
    }

    @Test
    void moodletsFadeEvenlyAndAreForgotten() {
        Mood mood = new Mood();
        mood.add(WORK, UNPAID, Map.of(ANGER, 40.0), 0);
        assertEquals(40, mood.level(ANGER));
        mood.update(UNPAID.duration() / 2);
        assertEquals(20, mood.level(ANGER));
        mood.update(UNPAID.duration());
        assertEquals(0, mood.level(ANGER));
        assertTrue(mood.active().isEmpty());
        assertEquals(Mood.NEUTRAL, mood.overall());
    }

    @Test
    void theSameThingAgainTopsUpToTheCap() {
        Mood mood = new Mood();
        mood.add(WORK, UNPAID, Map.of(ANGER, 40.0), 0);
        mood.add(WORK, UNPAID, Map.of(ANGER, 10.0), UNPAID.duration() / 2);
        assertEquals(30, mood.level(ANGER), "half of 40 left, plus 10");
        assertEquals(1, mood.about(Ref.category(TopicCategory.WORK)).size());
        for (int i = 0; i < 20; i++) mood.add(WORK, UNPAID, Map.of(ANGER, 10.0), UNPAID.duration());
        assertEquals(UNPAID.cap(), mood.level(ANGER));
    }

    @Test
    void differentCausesAddUp() {
        Mood mood = new Mood();
        mood.add(WORK, UNPAID, Map.of(ANGER, 20.0), 0);
        mood.add(HOME, UNPAID, Map.of(ANGER, 30.0), 0);
        assertEquals(50, mood.level(ANGER));
        assertEquals(HOME, mood.mainCause(ANGER));
        assertNull(mood.mainCause(FEAR));
        for (int i = 0; i < 9; i++) mood.add(WORK, UNPAID, Map.of(ANGER, 60.0), 0);
        assertEquals(90, mood.level(ANGER));
    }

    @Test
    void overallCountsJoyTheWorstFeelingAndHalfTheRest() {
        Mood mood = new Mood();
        mood.add(HOME, UNPAID, Map.of(JOY, 40.0), 0);
        assertEquals(70, mood.overall());
        assertEquals(JOY, mood.dominant());
        mood.add(WORK, UNPAID, Map.of(ANGER, 60.0, FEAR, 20.0), 0);
        assertEquals(35, mood.overall()); // 50 + 40/2 - (60 + 20/2)/2
        assertEquals("Angry", mood.describe());
    }

    @Test
    void personalityScalesWhatTheyFeel() {
        Personality none = new Personality(Map.of());
        for (Emotion e : Emotion.values()) assertEquals(1, MoodShaper.scale(e, false, 0, none));
        Personality touchy = new Personality(Map.of(PersonalityTraits.SENSITIVITY, 100, PersonalityTraits.PATIENCE, -100));
        assertEquals(1.5, MoodShaper.scale(SADNESS, false, 0, touchy));
        assertEquals(1.5, MoodShaper.scale(ANGER, false, 0, touchy));
        assertEquals(2, MoodShaper.scale(ANGER, true, 0, touchy), "sensitivity too when a person caused it, up to the limit");
        Personality introvert = new Personality(Map.of(PersonalityTraits.EXTROVERSION, -100));
        assertEquals(0.5, MoodShaper.scale(JOY, true, 0, introvert));
        assertEquals(1, MoodShaper.scale(JOY, false, 0, introvert), "only joy from people");
    }

    @Test
    void aFriendsHurtSaddensAndAnEnemysAngers() {
        Personality p = new Personality(Map.of());
        assertTrue(MoodShaper.scale(SADNESS, true, 80, p) > MoodShaper.scale(SADNESS, true, -80, p));
        assertTrue(MoodShaper.scale(ANGER, true, -80, p) > MoodShaper.scale(ANGER, true, 80, p));
        assertTrue(MoodShaper.scale(JOY, true, 80, p) > MoodShaper.scale(JOY, true, 0, p));
    }
}
