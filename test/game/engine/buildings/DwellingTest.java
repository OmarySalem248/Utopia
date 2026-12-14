package game.engine.buildings;

import game.engine.Game;
import game.engine.buildings.dwelling.House;
import game.engine.buildings.events.BuildingEvent;
import game.engine.buildings.events.ResidentMovedIn;
import game.engine.buildings.events.ResidentMovedOut;
import game.engine.colonist.Colonist;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DwellingTest {

    @Test
    void movingInLeavesTheOldHome() {
        Game game = new Game();
        Colonist c = game.getColony().getColonists().getFirst();
        Dwelling oldHome = c.getDwelling();
        assertNotNull(oldHome);

        House newHome = new House();
        assertTrue(newHome.addResident(c));
        assertSame(newHome, c.getDwelling());
        assertTrue(newHome.getResidents().contains(c));
        assertFalse(oldHome.getResidents().contains(c));
    }

    @Test
    void aFullHomeTurnsPeopleAway() {
        Game game = new Game();
        List<Colonist> colonists = game.getColony().getColonists();
        House home = new House(); // room for two
        assertTrue(home.addResident(colonists.get(0)));
        assertTrue(home.addResident(colonists.get(1)));

        Colonist third = colonists.get(2);
        Dwelling before = third.getDwelling();
        assertFalse(home.addResident(third));
        assertSame(before, third.getDwelling());
        assertEquals(2, home.getResidentCount());
    }

    @Test
    void movingOutLeavesThemHomelessAndFiresOnTheBuildingsBus() {
        Game game = new Game();
        Colonist c = game.getColony().getColonists().getFirst();
        House home = new House();
        List<BuildingEvent> seen = new ArrayList<>();
        home.events().subscribe(ResidentMovedIn.class, seen::add);
        home.events().subscribe(ResidentMovedOut.class, seen::add);

        home.addResident(c);
        c.moveOut();
        assertNull(c.getDwelling());
        assertTrue(home.getResidents().isEmpty());
        assertEquals(List.of(new ResidentMovedIn(c), new ResidentMovedOut(c)), seen);
    }
}
