package game.engine.colonist.mood;

import game.engine.Game;
import game.engine.actions.colonistActions.genericMacroActions.MacroAction;
import game.engine.actions.colonistActions.genericMacroActions.WithdrawAction;
import game.engine.actions.colonistActions.workAction.WorkAction;
import game.engine.colonist.ActionManager;
import game.engine.colonist.Colonist;
import game.engine.colonist.drives.ExtremeEmotionDrive;
import game.engine.colonist.mood.reactions.EmotionReaction;
import game.engine.colonist.mood.reactions.ReactionContext;
import game.engine.colonist.mood.reactions.WithdrawReaction;
import game.engine.colonist.personality.PersonalityTraits;
import game.engine.colonist.topics.Subject;
import game.engine.colonist.topics.TopicCategory;
import game.engine.event.timeline.TimelineEntry;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.*;

/** Extreme emotions: which way of coping, and withdrawing from start to finish. */
class ExtremeEmotionTest {

    private static EmotionReaction reaction(Emotion emotion, ToIntFunction<ReactionContext> fit) {
        return new EmotionReaction() {
            @Override public Emotion emotion() { return emotion; }
            @Override public int fit(ReactionContext ctx) { return fit.applyAsInt(ctx); }
            @Override public MacroAction start(ReactionContext ctx) { return null; }
            @Override public String describe() { return "test"; }
        };
    }

    private static ActionManager someone(Game game) { return game.getMap().getAvatars().getFirst().getActionManager(); }

    private static void setExtroversion(Colonist c, int value) {
        c.getPersonality().modTrait(PersonalityTraits.EXTROVERSION, value - c.getPersonality().getTrait(PersonalityTraits.EXTROVERSION));
    }

    private static void grieve(Colonist c, TopicCategory cause, int tick) {
        // Topped up to the cap (90)
        c.getMood().add(Subject.of(cause), MoodletKind.STARVING_TO_DEATH, Map.of(Emotion.SADNESS, 90.0), tick);
    }

    @Test
    void differentUtopiansCopeDifferently() {
        ActionManager am = someone(new Game());
        EmotionReaction company = reaction(Emotion.SADNESS, c -> Math.max(0, c.personality().getTrait(PersonalityTraits.EXTROVERSION)));
        EmotionReaction solitude = reaction(Emotion.SADNESS, c -> Math.max(0, -c.personality().getTrait(PersonalityTraits.EXTROVERSION)));
        EmotionReaction rage = reaction(Emotion.ANGER, c -> 1000);
        List<EmotionReaction> all = List.of(rage, company, solitude);
        ReactionContext ctx = new ReactionContext(am, Emotion.SADNESS, null, 0);
        Random rng = new Random(1);

        setExtroversion(am.getColonist(), 80);
        for (int i = 0; i < 50; i++) assertSame(company, ExtremeEmotionDrive.pick(all, ctx, rng));
        setExtroversion(am.getColonist(), -80);
        for (int i = 0; i < 50; i++) assertSame(solitude, ExtremeEmotionDrive.pick(all, ctx, rng));
        setExtroversion(am.getColonist(), 0);
        assertNull(ExtremeEmotionDrive.pick(all, ctx, rng), "nothing suits them");
    }

    @Test
    void withdrawingSuitsIntrovertsAndNeedsAHome() {
        ActionManager am = someone(new Game());
        Colonist c = am.getColonist();
        WithdrawReaction withdraw = new WithdrawReaction();
        ReactionContext ctx = new ReactionContext(am, Emotion.SADNESS, null, 0);
        setExtroversion(c, -100);
        int introvert = withdraw.fit(ctx);
        setExtroversion(c, 100);
        assertTrue(introvert > withdraw.fit(ctx) && withdraw.fit(ctx) > 0);
        assertEquals(0, withdraw.fit(new ReactionContext(am, Emotion.SADNESS, Subject.of(TopicCategory.HUNGER), 0)), "food is what they need");
        c.moveOut();
        assertEquals(0, withdraw.fit(ctx));
    }

    @Test
    void anOverwhelminglySadUtopianStaysHomeForAWhileThenGoesBackToNormal() {
        Game game = new Game();
        ActionManager am = someone(game);
        Colonist c = am.getColonist();
        AtomicInteger withdrew = new AtomicInteger(), back = new AtomicInteger();
        game.getEventBus().timeline().subscribe(TimelineEntry.class, e -> {
            if (e.text().startsWith("withdrew")) withdrew.incrementAndGet();
            if (e.text().equals("is facing the world again")) back.incrementAndGet();
        });
        for (int i = 0; i < 9 * 60; i++) game.getClock().tickOnce(); // mid-morning, up and about
        c.modHunger(-100);

        int waited = 0;
        while (withdrew.get() == 0 && waited++ < 600) {
            grieve(c, TopicCategory.HOME, am.getTime().tick());
            game.getClock().tickOnce();
        }
        assertEquals(1, withdrew.get());
        assertTrue(waited >= ExtremeEmotionDrive.ENDURES, "only once it has lasted: " + waited);

        int ticks = 0;
        boolean gotHome = false;
        while (back.get() == 0 && ticks++ < 1440) {
            grieve(c, TopicCategory.HOME, am.getTime().tick());
            c.modHunger(-100); // hunger would interrupt it
            game.getClock().tickOnce();
            gotHome |= am.status().getatHome();
            // The tick they put it down in, the finished work is still on its way out
            if (ticks > 1 && back.get() == 0) assertFalse(am.getQueue().isQueued(WorkAction.class), "working while withdrawn");
        }
        assertTrue(gotHome);
        assertEquals(1, back.get(), "never came back out");
        assertFalse(am.getQueue().isQueued(WithdrawAction.class));

        // Still sad, but it doesn't happen again straight away
        for (int i = 0; i < 300; i++) {
            grieve(c, TopicCategory.HOME, am.getTime().tick());
            game.getClock().tickOnce();
        }
        assertEquals(1, withdrew.get());
    }
}
