package game.engine.colonist;

import game.engine.Game;
import game.engine.colonist.topics.experience.Experience;
import game.engine.colonist.topics.experience.HomeExperience;
import game.engine.colonist.topics.experience.MoneyExperience;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Each Utopian's own bus of experiences: fired from anywhere, handled on their next tick. */
class ExperienceBusTest {

    private static ActionManager anyone(Game game) {
        ColonistAvatar av = game.getMap().getAvatars().getFirst();
        return av.getActionManager();
    }

    @Test
    void walletChangesAreHandledOnTheColonistsNextTickNotWhenFired() throws InterruptedException {
        Game game = new Game();
        ActionManager am = anyone(game);
        List<Integer> seenBalances = new ArrayList<>();
        am.events().subscribe(MoneyExperience.WalletChanged.class, e -> seenBalances.add(am.getColonist().getWallet().getBalance()));

        Thread payer = new Thread(() -> am.getColonist().getWallet().add(50, "test"));
        payer.start();
        payer.join();
        assertTrue(seenBalances.isEmpty(), "handled before the colonist's tick");

        game.getClock().tickOnce();
        assertEquals(List.of(am.getColonist().getWallet().getBalance()), seenBalances);

        game.getClock().tickOnce();
        assertEquals(1, seenBalances.size(), "handled again on a later tick");
    }

    @Test
    void anyoneCanGiveAColonistAnExperience() {
        Game game = new Game();
        ActionManager am = anyone(game);
        List<Experience> seen = new ArrayList<>();
        am.events().subscribe(HomeExperience.ContentsChanged.class, seen::add);

        am.experience(new HomeExperience.ContentsChanged());
        assertTrue(seen.isEmpty());
        game.getClock().tickOnce();
        assertEquals(List.of(new HomeExperience.ContentsChanged()), seen);
    }
}
