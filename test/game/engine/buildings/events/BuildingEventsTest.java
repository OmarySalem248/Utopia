package game.engine.buildings.events;

import game.engine.Game;
import game.engine.buildings.workplaces.CraftsArea;
import game.engine.buildings.workplaces.LumberMill;
import game.engine.colonist.Colonist;
import game.engine.crafting.CraftOrder;
import game.engine.inventory.items.resources.Wood;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BuildingEventsTest {

    @Test
    void assigningAndUnassigningAWorkerFiresOnTheBuildingsBus() {
        Game game = new Game();
        Colonist c = game.getColony().getColonists().getFirst();
        c.unassignBuilding();
        LumberMill mill = new LumberMill();
        List<BuildingEvent> seen = new ArrayList<>();
        mill.events().subscribe(WorkerAssigned.class, seen::add);
        mill.events().subscribe(WorkerRemoved.class, seen::add);

        c.assignBuilding(mill);
        c.unassignBuilding();
        assertEquals(List.of(new WorkerAssigned(c), new WorkerRemoved(c)), seen);
    }

    @Test
    void inventoryChangesFireOnlyWhenSomethingChanged() {
        LumberMill mill = new LumberMill();
        List<BuildingEvent> seen = new ArrayList<>();
        mill.events().subscribe(InventoryChanged.class, seen::add);

        Wood wood = new Wood();
        mill.getInv().add(wood, 3);
        mill.getInv().remove(wood, 1);
        mill.getInv().remove(wood, 50); // not enough: nothing changes
        assertEquals(2, seen.size());
    }

    @Test
    void workshopOrdersFireOnTheWorkshopsBus() {
        CraftsArea area = new CraftsArea();
        List<CraftOrder> added = new ArrayList<>();
        area.events().subscribe(CraftOrderAdded.class, e -> added.add(e.order()));

        CraftOrder order = area.addOrder(area.getRecipes().getFirst(), 2);
        assertEquals(List.of(order), added);
    }

    @Test
    void oneBuildingsEventsDontReachAnother() {
        LumberMill a = new LumberMill(), b = new LumberMill();
        List<BuildingEvent> seen = new ArrayList<>();
        b.events().subscribeAll(seen::add);
        a.getInv().add(new Wood(), 1);
        assertTrue(seen.isEmpty());
    }
}
