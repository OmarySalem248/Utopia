package game.engine.map;

import game.engine.actions.interactions.ChitChatAction;
import game.engine.colonist.Colonist;
import game.engine.colonist.ColonistAvatar;
import game.engine.colonist.career.profession.ProfessionRegistry;
import game.engine.colonist.personality.Personality;
import game.engine.map.tiles.Tile;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Who is in reach is kept up to date as people step from tile to tile, with no scanning. */
class ReachTest {

    private static ColonistAvatar place(GameMap map, String name, int col, int row) {
        Colonist c = new Colonist(null, name, ProfessionRegistry.get("Unemployed"), 30, 1000, 1, 'F', new Personality(Map.of()));
        ColonistAvatar av = new ColonistAvatar(c, map.getTile(col, row));
        map.addAvatar(av);
        return av;
    }

    private static void step(ColonistAvatar av, Tile to) {
        av.getCurrentTile().colonistExit(av);
        to.colonistEnter(av);
        av.setCurrentTile(to);
    }

    @Test
    void steppingNextToSomeoneBringsThemIntoReachBothWays() {
        GameMap map = new GameMap(10, 10);
        ColonistAvatar a = place(map, "A", 2, 2);
        ColonistAvatar b = place(map, "B", 6, 6);
        assertTrue(a.inReach().isEmpty());

        step(b, map.getTile(3, 3)); // diagonal neighbour
        assertEquals(List.of(b), a.inReach());
        assertEquals(List.of(a), b.inReach());
        assertEquals(List.of(b), a.takeNewcomers());
        assertTrue(a.takeNewcomers().isEmpty(), "a newcomer is only new once");

        step(b, map.getTile(4, 3)); // two columns away: out of reach
        assertTrue(a.inReach().isEmpty());
        assertTrue(b.inReach().isEmpty());
    }

    @Test
    void edgeTilesHaveSmallerNeighbourhoods() {
        GameMap map = new GameMap(10, 10);
        assertEquals(4, map.getTile(0, 0).getNeighbourhood().size());
        assertEquals(9, map.getTile(5, 5).getNeighbourhood().size());
    }

    @Test
    void theOthersEmptyBatteryDoesNotStopSomeoneStartingAChat() {
        GameMap map = new GameMap(10, 10);
        Colonist a = place(map, "A", 2, 2).getColonist();
        Colonist b = place(map, "B", 3, 2).getColonist();
        b.drainSocialBattery(10_000);
        assertTrue(new ChitChatAction(a, b).claim(0), "A can't see B's battery");

        Colonist c = place(map, "C", 5, 5).getColonist();
        Colonist d = place(map, "D", 6, 5).getColonist();
        c.drainSocialBattery(10_000);
        assertFalse(new ChitChatAction(c, d).claim(0), "but their own empty battery does");
    }
}
