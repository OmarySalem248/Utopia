package game.engine.buildings;

import game.engine.Game;
import game.engine.buildings.misc.Utopilab;
import game.engine.colonist.Colonist;
import game.engine.colonist.ColonistAvatar;
import game.engine.colonist.ColonistTaste;
import game.engine.inventory.items.consumable.food.Flavour;
import game.engine.colonist.UtopianDesign;
import game.engine.colonist.personality.PersonalityTraits;
import game.engine.colonist.personality.Quirk;
import game.engine.economy.Treasury;
import game.engine.map.tiles.Tile;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class UtopilabTest {

    private static UtopianDesign design(Object... traitValues) {
        Map<PersonalityTraits, Integer> traits = new EnumMap<>(PersonalityTraits.class);
        for (int i = 0; i < traitValues.length; i += 2) traits.put((PersonalityTraits) traitValues[i], (Integer) traitValues[i + 1]);
        return new UtopianDesign("Vera", 'F', 'B', traits);
    }

    @Test
    void blankDesignCostsTheBasePrice() {
        assertEquals(1000, design().totalPrice());
    }

    @Test
    void everyPositivePointIsBought() {
        assertEquals(1010, design(PersonalityTraits.FRIENDLINESS, 1).totalPrice());
        assertEquals(1250, design(PersonalityTraits.FRIENDLINESS, 25).totalPrice());
    }

    @Test
    void boughtPointsGetPricier() {
        // 50 bought: 25 at 10, 25 at 15
        assertEquals(1000 + 250 + 375, design(PersonalityTraits.FRIENDLINESS, 50).totalPrice());
        // 100 bought: 25 each at 10, 15, 20, 25
        assertEquals(1000 + 250 + 375 + 500 + 625, design(PersonalityTraits.FRIENDLINESS, 100).totalPrice());
    }

    @Test
    void negativeTraitsGiveBackPoints() {
        UtopianDesign d = design(PersonalityTraits.FRIENDLINESS, 100, PersonalityTraits.PATIENCE, -50);
        assertEquals(50, d.refunds());
        assertEquals(50, d.boughtPoints());
        assertEquals(1000 + 250 + 375, d.totalPrice());
    }

    @Test
    void pointCapLimitsUsedPoints() {
        UtopianDesign d = design(PersonalityTraits.FRIENDLINESS, 100, PersonalityTraits.HUMOUR, 100,
                PersonalityTraits.ROMANCE, 1);
        assertFalse(d.fitsCap(Utopilab.START_POINT_CAP));
        assertTrue(design(PersonalityTraits.FRIENDLINESS, 100, PersonalityTraits.HUMOUR, 100).fitsCap(200));
    }

    @Test
    void aDesignNeedsExactlyThreeQuirks() {
        Map<PersonalityTraits, Integer> none = Map.of();
        ColonistTaste taste = ColonistTaste.neutral();
        assertFalse(design().hasAllQuirks());
        assertFalse(new UtopianDesign("Vera", 'F', 'B', none, taste, Set.of(Quirk.NERD, Quirk.EGOMANIAC)).hasAllQuirks());
        assertTrue(new UtopianDesign("Vera", 'F', 'B', none, taste,
                Set.of(Quirk.NERD, Quirk.EGOMANIAC, Quirk.SEDUCTIVE)).hasAllQuirks());
        assertFalse(new UtopianDesign("Vera", 'F', 'B', none, taste,
                Set.of(Quirk.NERD, Quirk.EGOMANIAC, Quirk.SEDUCTIVE, Quirk.WORKAHOLIC)).hasAllQuirks());
    }

    @Test
    void spendRefusesWhenShortAndLogs() {
        Treasury t = new Treasury(500);
        assertFalse(t.spend(501, "too much"));
        assertEquals(500, t.getPlayerPool());
        assertTrue(t.spend(200, "Utopilab: Vera"));
        assertEquals(300, t.getPlayerPool());
        assertTrue(t.recent().getFirst().contains("Utopilab: Vera"));
    }

    private static Utopilab placeLab(Game game) {
        Utopilab lab = new Utopilab();
        for (int row = 0; row < 40; row++) {
            for (int col = 0; col < 40; col++) {
                Tile tile = game.getMap().getTile(col, row);
                if (tile != null && !tile.hasBuilding() && !tile.hasEnviro() && tile.getBuildProject() == null) {
                    game.getMap().placeBuilding(lab, col, row);
                    game.getColony().addBuilding(lab);
                    return lab;
                }
            }
        }
        throw new IllegalStateException("no empty tile");
    }

    private static void tick(Game game, long ticks) {
        for (int i = 0; i < ticks; i++) game.getClock().tickOnce();
    }

    @Test
    void utopianGrowsAndStepsOut() {
        Game game = new Game();
        Utopilab lab = placeLab(game);
        int before = game.getColony().getPopulation();
        UtopianDesign base = design(PersonalityTraits.FRIENDLINESS, 80, PersonalityTraits.PATIENCE, -20);
        ColonistTaste sweetTooth = new ColonistTaste(Map.of(Flavour.SWEETNESS, 90, Flavour.BITTERNESS, -60));
        Set<Quirk> quirks = Set.of(Quirk.NERD, Quirk.GOSSIPER, Quirk.TASTELESS);
        UtopianDesign d = new UtopianDesign("Vera", 'F', 'B', base.getTraits(), sweetTooth, quirks);
        assertEquals(base.totalPrice(), d.totalPrice(), "tastes and quirks are free");

        assertTrue(lab.getFreeTube().start(d, game.getEventBus(), game.getClock().getTick()));
        assertNull(lab.getFreeTube(), "the only tube is in use");
        tick(game, UtopianDesign.GROW_TICKS - 60);
        assertEquals(before, game.getColony().getPopulation(), "out too early");
        tick(game, 120);

        assertEquals(before + 1, game.getColony().getPopulation());
        Colonist vera = game.getColony().getColonists().getLast();
        assertEquals("Vera", vera.getName());
        assertEquals(18, vera.getAge());
        assertEquals('B', vera.getSexuality());
        assertEquals(80, vera.getPersonality().getTrait(PersonalityTraits.FRIENDLINESS));
        assertEquals(-20, vera.getPersonality().getTrait(PersonalityTraits.PATIENCE));
        assertEquals(quirks, vera.getPersonality().getQuirks());
        ColonistAvatar avatar = game.getMap().getAvatars().stream()
                .filter(a -> a.getColonist() == vera).findFirst().orElseThrow();
        assertNotNull(avatar.getActionManager());
        assertEquals(90, avatar.getActionManager().getMind().taste().like(Flavour.SWEETNESS));
        assertEquals(-60, avatar.getActionManager().getMind().taste().like(Flavour.BITTERNESS));
        assertNotNull(lab.getFreeTube(), "tube is free again");
    }

    @Test
    void waitsForAHomeUnlessTheRequirementIsOff() {
        Game game = new Game();
        Utopilab lab = placeLab(game);
        Dwelling home;
        while ((home = game.findFreeHome()) != null) home.addResident(new Colonist(game.getColony(), "Filler", 'M'));
        int before = game.getColony().getPopulation();

        lab.getFreeTube().start(design(), game.getEventBus(), game.getClock().getTick());
        tick(game, UtopianDesign.GROW_TICKS + 180);
        assertEquals(before, game.getColony().getPopulation(), "came out with no free home");
        assertTrue(lab.getTubes().getFirst().getStatus(game.getClock().getTick()).contains("waiting"));

        lab.setRequireHome(false);
        tick(game, 61);
        assertEquals(before + 1, game.getColony().getPopulation());
        assertNull(game.getColony().getColonists().getLast().getDwelling());
    }
}
