package game.engine.economy;

import game.engine.Game;
import game.engine.actions.colonyActions.AssignAction;
import game.engine.buildings.EmployingBuilding;
import game.engine.colonist.Colonist;
import game.engine.colonist.career.profession.ProfessionRegistry;
import game.engine.colonist.mind.Ref;
import game.engine.colonist.mood.Emotion;
import game.engine.colonist.mood.Mood;
import game.engine.colonist.topics.TopicCategory;
import game.engine.time.GameTime;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PayrollTest {

    // Payroll at 09:00 on a Monday pays for 08:00-09:00, when farmers are on shift
    private static final GameTime NINE_AM = new GameTime(0, 9, 1, 1, 60);

    private static Colonist farmer(Game game) {
        return game.getColony().getColonists().stream()
                .filter(c -> c.getProfession() == ProfessionRegistry.get("Farmer"))
                .findFirst().orElseThrow();
    }

    @Test
    void onShiftColonistsArePaidTheirHourlyWage() {
        Game game = new Game();
        Colonist farmer = farmer(game);
        new Payroll(game.getColony(), game.getEventBus()).payHour(NINE_AM);
        assertEquals(100 + Treasury.DEFAULT_WAGE, farmer.getWallet().getBalance());
        assertEquals(0, farmer.getUnpaidHours());
    }

    @Test
    void unpaidHoursAngerThemAndOnlyComeDownOneAtATime() {
        Game game = new Game();
        Treasury t = game.getColony().getTreasury();
        Colonist farmer = farmer(game);
        Payroll payroll = new Payroll(game.getColony(), game.getEventBus());
        t.transferToIndustry(Industry.MINING, t.getPlayerPool()); // nothing left for farmers

        assertEquals(0, farmer.getMood().level(Emotion.ANGER));
        for (int i = 0; i < 3; i++) payroll.payHour(NINE_AM);
        assertEquals(3, farmer.getUnpaidHours());
        game.getClock().tickOnce(); // felt on their next tick
        assertTrue(farmer.getMood().level(Emotion.ANGER) > 0);
        assertTrue(farmer.getMood().overall() < Mood.NEUTRAL);
        assertEquals(1, farmer.getMood().about(Ref.category(TopicCategory.WORK)).size(), "one moodlet, topped up");

        t.transferToIndustry(Industry.FARMING, 0); // no-op
        t.applySale(100, new SaleSplit(100, 0, java.util.Map.of()), null, "test");
        payroll.payHour(NINE_AM);
        assertEquals(2, farmer.getUnpaidHours(), "a paid hour takes off one");
    }

    @Test
    void unpaidHoursSurviveQuittingAndRehiring() {
        Game game = new Game();
        Colonist farmer = farmer(game);
        EmployingBuilding farm = farmer.getAssignedBuilding();
        for (int i = 0; i < 25; i++) farmer.recordUnpaidHour();
        assertTrue(farmer.wantsToQuit());

        farmer.unassignBuilding();
        assertFalse(farmer.wantsToQuit(), "nothing left to quit");
        assertTrue(game.getColony().performAction(new AssignAction(farmer, farm)));
        assertEquals(25, farmer.getUnpaidHours());
        assertTrue(farmer.wantsToQuit());
    }

    @Test
    void hiringNeedsCreditsFor24HoursOfPay() {
        Game game = new Game();
        Treasury t = game.getColony().getTreasury();
        Colonist farmer = farmer(game);
        EmployingBuilding farm = farmer.getAssignedBuilding();
        farmer.unassignBuilding();

        t.transferToIndustry(Industry.MINING, t.getPlayerPool() - (24 * Treasury.DEFAULT_WAGE - 1));
        assertFalse(game.getColony().performAction(new AssignAction(farmer, farm)), "one credit short");

        t.applySale(1, new SaleSplit(100, 0, java.util.Map.of()), null, "test");
        assertTrue(game.getColony().performAction(new AssignAction(farmer, farm)));
    }

    @Test
    void industryBudgetCountsTowardsHiring() {
        Game game = new Game();
        Treasury t = game.getColony().getTreasury();
        Colonist farmer = farmer(game);
        EmployingBuilding farm = farmer.getAssignedBuilding();
        farmer.unassignBuilding();
        t.transferToIndustry(Industry.FARMING, t.getPlayerPool()); // all of it into farming
        assertTrue(game.getColony().performAction(new AssignAction(farmer, farm)));
    }
}
