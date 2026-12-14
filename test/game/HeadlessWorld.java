package game;

import game.engine.Game;
import game.engine.buildings.dwelling.House;
import game.engine.buildings.recreation.Cafe;
import game.engine.buildings.recreation.Park;
import game.engine.colonist.Colonist;
import game.engine.colonist.career.profession.ProfessionRegistry;
import game.engine.colonist.personality.Personality;
import game.engine.inventory.items.consumable.food.Utopiberry;
import game.engine.map.GameMap;
import game.engine.map.tiles.Tile;

import java.util.Map;

import static game.engine.buildings.WorkshopTest.emptyTileNear;

/**
 * The default game plus somewhere to relax, for headless runs: a Park and a Cafe among the houses, and an
 * eighth Utopian (Frankie, a Barista with a home of their own) working the Cafe, stocked with Utopiberries.
 * The real starting map ({@code GameMap.getBasicMap}) is left as it is.
 */
public final class HeadlessWorld {

    /** Utopiberries the Cafe starts with: enough for a couple of weeks of orders. */
    public static final int CAFE_STOCK = 300;

    public record World(Game game, Park park, Cafe cafe, Colonist barista) {}

    private HeadlessWorld() {}

    public static World withParkAndCafe() {
        Game game = new Game();
        GameMap map = game.getMap();

        // The houses run diagonally from (10,12); both venues sit along that line, where everyone walks past
        Park park = new Park();
        place(game, park, emptyTileNear(map, map.getTile(12, 14)));
        Cafe cafe = new Cafe();
        place(game, cafe, emptyTileNear(map, map.getTile(15, 17)));
        cafe.getInv().add(new Utopiberry(), CAFE_STOCK);

        Colonist barista = new Colonist(game.getColony(), "Frankie", ProfessionRegistry.get("Barista"), 30, 1000, 1,
                'F', new Personality(Map.of()));
        House home = new House();
        Tile homeTile = emptyTileNear(map, map.getTile(17, 19));
        place(game, home, homeTile);
        home.addResident(barista);
        game.addColonist(barista, homeTile);
        game.getColony().initializeRelationships();
        barista.assignBuilding(cafe);
        return new World(game, park, cafe, barista);
    }

    private static void place(Game game, game.engine.buildings.Building building, Tile tile) {
        game.getMap().placeBuilding(building, tile.col, tile.row);
        game.getColony().addBuilding(building);
    }
}
