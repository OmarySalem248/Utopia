package game.engine.buildings.workplaces;

import game.engine.buildings.events.CraftOrderAdded;
import game.engine.Game;
import game.engine.buildings.BuildingType;
import game.engine.buildings.EmployingBuilding;
import game.engine.colonist.Colonist;
import game.engine.crafting.CraftOrder;
import game.engine.crafting.Recipe;
import game.engine.engineering.Discipline;
import game.engine.engineering.EngineeringRequest;
import game.engine.event.GameEventBus;
import game.engine.inventory.items.Item;
import game.engine.inventory.items.ItemType;
import game.windows.buildingPanels.BuildingStatPanel;
import game.windows.buildingPanels.WorkshopPanel;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A workplace where engineers turn inputs into goods (see {@code WorkshopTaskAction}). Nobody is
 * staffed here: the player places {@link CraftOrder}s, each fires an {@code EngineeringRequest} that
 * reaches the nearest Engineering Hub, and an engineer from there comes to fetch the inputs from
 * storage, make one unit at a time here and haul the output to storage.
 */
public abstract class Workshop extends EmployingBuilding {

    /** Engineers that can work here at once (each on a different order). */
    public static final int MAX_ENGINEERS = 2;

    private final List<CraftOrder> orders = new ArrayList<>();
    private final List<Colonist> engineers = new ArrayList<>();
    private BuildingStatPanel gamePanel;

    protected Workshop(String name, int storage) {
        super(name, MAX_ENGINEERS, storage, BuildingType.WORKPLACE);
    }

    /** What can be made here. */
    public abstract List<Recipe> getRecipes();

    /** Which hub queue this workshop's orders go into. */
    public abstract Discipline getDiscipline();

    /** Nobody is employed at a workshop: engineers come from the hub for each order. */
    @Override
    public boolean canAssign(Colonist c) { return false; }

    // ----- Engineers working here (changed by the hub as tasks are claimed and released) -----

    public synchronized boolean hasEngineerSlot() { return engineers.size() < MAX_ENGINEERS; }

    public synchronized void addEngineer(Colonist c) { if (!engineers.contains(c)) engineers.add(c); }

    public synchronized void removeEngineer(Colonist c) { engineers.remove(c); }

    public synchronized List<Colonist> getEngineers() { return List.copyOf(engineers); }

    // shortcut: always 1.0; workshop upgrades will raise it
    /** Crafting time is divided by this. */
    public double getSpeedMultiplier() { return 1.0; }

    /** Ticks to make one unit of {@code recipe} here, at least 1. */
    public int craftTicks(Recipe recipe) {
        return Math.max(1, (int) Math.round(recipe.ticks() / getSpeedMultiplier()));
    }

    /** Item types this workshop's recipes make: what engineers haul to storage. */
    public Set<ItemType> getOutputTypes() {
        Set<ItemType> types = EnumSet.noneOf(ItemType.class);
        for (Recipe r : getRecipes()) types.add(r.make().getType());
        return types;
    }

    /** Orders {@code quantity} of {@code recipe}; null if it isn't made here or the quantity is not positive. */
    public synchronized CraftOrder addOrder(Recipe recipe, int quantity) {
        if (!getRecipes().contains(recipe) || quantity <= 0) return null;
        CraftOrder order = new CraftOrder(recipe, quantity);
        orders.add(order);
        events().fire(new CraftOrderAdded(order));
        return order;
    }

    /** Places the order and asks for an engineer: fires an {@link EngineeringRequest} on {@code bus}. */
    public CraftOrder addOrder(Recipe recipe, int quantity, GameEventBus bus) {
        CraftOrder order = addOrder(recipe, quantity);
        if (order != null) {
            bus.engineering().fire(new EngineeringRequest(this, order));
        }
        return order;
    }

    /** Open orders, oldest first. */
    public synchronized List<CraftOrder> getOrders() {
        orders.removeIf(o -> !o.isOpen());
        return List.copyOf(orders);
    }

    /** Whether one unit's inputs are here. */
    public boolean hasInputsFor(Recipe recipe) {
        synchronized (getInv()) {
            for (Map.Entry<Class<? extends Item>, Integer> in : recipe.inputs().entrySet()) {
                if (!getInv().hasItem(in.getKey(), in.getValue())) return false;
            }
            return true;
        }
    }

    /** Takes one unit's inputs out of this workshop; false (nothing taken) if any are missing. */
    public boolean takeInputsFor(Recipe recipe) {
        synchronized (getInv()) {
            if (!hasInputsFor(recipe)) return false;
            for (Map.Entry<Class<? extends Item>, Integer> in : recipe.inputs().entrySet()) {
                int left = in.getValue();
                for (var stack : getInv().getByClass(in.getKey())) {
                    if (left <= 0) break;
                    left -= getInv().take(stack, left);
                }
            }
            return true;
        }
    }

    /** The order panel. Needs the game to fire requests from, so not {@link #buildPanel()}. */
    public synchronized BuildingStatPanel getPanel(Game game) {
        if (gamePanel == null) gamePanel = new WorkshopPanel(this, game.getEventBus());
        return gamePanel;
    }
}
