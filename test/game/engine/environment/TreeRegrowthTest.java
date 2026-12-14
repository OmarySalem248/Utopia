package game.engine.environment;

import game.engine.Game;
import game.engine.event.events.EnviroDamageEvent;
import game.engine.event.events.TreeGrownEvent;
import game.engine.map.tiles.Coords;
import game.engine.map.tiles.Tile;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TreeRegrowthTest {

    @Test
    void felledTreeRegrowsThroughTheEnvironmentBus() {
        Game game = new Game();
        Tile tile = game.getMap().getTile(16, 6); // an oak in the starting grove
        Tree oak = assertInstanceOf(Tree.class, tile.getEnviro());
        List<TreeGrownEvent> grown = new ArrayList<>();
        game.getEventBus().environment().subscribe(TreeGrownEvent.class, grown::add);

        EnviroDamageEvent hit = new EnviroDamageEvent(new Coords(16, 6), oak.getId(), Integer.MAX_VALUE);
        game.getEventBus().environment().fire(hit);
        assertTrue(hit.result().felled);
        GrowingTree sapling = assertInstanceOf(GrowingTree.class, tile.getEnviro());

        sapling.tick(null); // what the clock does after the growth time
        assertEquals(1, grown.size());
        assertEquals(new Coords(16, 6), grown.getFirst().coords());
        Tree regrown = assertInstanceOf(Tree.class, tile.getEnviro());
        assertEquals(oak.getName(), regrown.getName());
        assertTrue(game.getMap().getEnviroObjects().contains(regrown));
        assertFalse(game.getMap().getEnviroObjects().contains(sapling));
    }
}
