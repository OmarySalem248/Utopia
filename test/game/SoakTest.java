package game;

import game.engine.Game;
import game.engine.colonist.Colonist;
import game.engine.economy.Industry;
import game.engine.economy.Treasury;
import game.engine.event.GameEventListener;
import game.engine.event.GameEventType;
import game.engine.event.timeline.TimelineEntry;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Runs the default game, plus a Park and a staffed Cafe ({@link HeadlessWorld}), headless for several in-game days.
 * Fails on any exception, and if nobody ever relaxes at the Park or is served at the Cafe.
 */
class SoakTest {

    private static final int DAYS = 7;

    @Test
    void gameRunsForAWeekWithoutExceptions() {
        // shortcut: GameClock reports a failed conflict group with printStackTrace, so stderr is scanned; replace once GameClock exposes failures
        PrintStream realErr = System.err;
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        System.setErr(new PrintStream(err, true));
        try {
            Game game = HeadlessWorld.withParkAndCafe().game();
            AtomicInteger parkVisits = new AtomicInteger(), cafeMeals = new AtomicInteger();
            game.getEventBus().subscribe(GameEventType.TIMELINE, (GameEventListener<TimelineEntry>) e -> {
                String text = e.data().text();
                if (text.startsWith("went to Park")) parkVisits.incrementAndGet();
                if (text.equals("ate Muffin") || text.equals("ate Smoothie")) cafeMeals.incrementAndGet();
            });
            long credits = totalCredits(game);
            for (int i = 0; i < DAYS * 1440; i++) game.getClock().tickOnce();
            assertTrue(parkVisits.get() > 0, "nobody went to the Park");
            assertTrue(cafeMeals.get() > 0, "nobody was served at the Cafe");
            assertTrue(game.getClock().getDay() >= DAYS);
            // Nothing is sold in the default game, so wages only move credits around
            assertEquals(credits, totalCredits(game), "credits appeared or vanished");
            assertTrue(game.getColony().getTreasury().getPlayerPool() < Treasury.STARTING_CREDITS, "no wages paid");
        } finally {
            System.setErr(realErr);
        }
        assertFalse(err.toString().contains("Exception"), err::toString);
    }

    private static long totalCredits(Game game) {
        Treasury t = game.getColony().getTreasury();
        long total = t.getPlayerPool();
        for (Industry i : Industry.values()) total += t.getBudget(i);
        for (Colonist c : game.getColony().getColonists()) total += c.getWallet().getBalance();
        return total;
    }
}
