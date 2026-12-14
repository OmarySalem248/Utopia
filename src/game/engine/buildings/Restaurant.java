package game.engine.buildings;

import game.engine.buildings.events.OrderPlaced;
import game.engine.colonist.Colonist;
import game.engine.colonist.career.job.BaristaJob;
import game.engine.economy.SaleSplit;
import game.engine.inventory.Inventory;
import game.engine.inventory.items.Item;
import game.engine.inventory.items.consumable.food.Preparable;
import game.windows.buildingPanels.BuildingStatPanel;
import game.windows.buildingPanels.RestaurantPanel;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** A building that serves food from a player-editable {@link Menu}. */
public abstract class Restaurant extends EmployingBuilding {

    private final Menu menu;
    private final List<Order> orders = new ArrayList<>();
    private final SaleSplit split = SaleSplit.cafeDefault();

    /** @param menuKind what may go on the menu, e.g. PreparableCafe.class */
    public Restaurant(String name, int limit, int storage, Class<? extends Preparable> menuKind) {
        super(name, limit, storage, BuildingType.RESTRAUNT);
        this.menu = new Menu(menuKind);
    }

    public Menu getMenu() { return menu; }

    /** How each sale here is divided between the player, the serving barista and industries. */
    public SaleSplit getSplit() { return split; }

    /** What a paying {@code customer} orders from the menu, or null if nothing will do. */
    public Preparable chooseFor(Colonist customer) {
        return chooseFor(customer, false);
    }

    /**
     * What {@code customer} orders from the menu, or null if nothing will do:
     * the most filling item the restaurant can make right now that they can afford.
     * @param free no charge (a staff meal): cost won't limit the choice, other preferences still will
     */
    public Preparable chooseFor(Colonist customer, boolean free) {
        Preparable best = null;
        int means = free ? Integer.MAX_VALUE : customer.getWallet().getBalance();
        for (Menu.Entry entry : menu.entries()) {
            Preparable item = entry.item();
            if (canMake(item) && item.getPrice() <= means && (best == null || item.getFilling() > best.getFilling())) best = item;
        }
        return best;
    }

    public boolean canMake(Preparable item) {
        for (Map.Entry<Class<? extends Item>, Integer> need : item.getIngredients().entrySet()) {
            if (!getInv().hasItem(need.getKey(), need.getValue())) return false;
        }
        return true;
    }

    /**
     * Takes the order (from an OrderPlacedEvent on the economy bus): the customer pays (held until the hand-over), its
     * ingredients come out of stock and it goes to the restaurant's list and its barista's.
     * Cancelled if the ingredients have gone meanwhile or the customer can't pay.
     */
    public synchronized void placeOrder(Order order) {
        Inventory inv = getInv();
        synchronized (inv) { // check and take as one step: staff on other threads use the same stock
            if (!canMake(order.getItem())) {
                order.cancel();
                return;
            }
            // Paid up front and held by the order: refunded if it's cancelled, shared out on hand-over
            int price = order.isFree() ? 0 : order.getItem().getPrice();
            if (price > 0) {
                if (!order.getCustomer().getWallet().trySpend(price, ((Item) order.getItem()).getName() + " at " + name)) {
                    order.cancel();
                    return;
                }
                order.holdPayment(price);
            }
            for (Map.Entry<Class<? extends Item>, Integer> need : order.getItem().getIngredients().entrySet()) {
                Item ingredient = inv.getByClass(need.getKey()).getFirst().getItem();
                inv.remove(ingredient, need.getValue());
                order.addIngredient(ingredient, need.getValue());
            }
        }
        orders.removeIf(o -> !o.isOpen());
        orders.add(order);
        if (order.getBarista().getJob() instanceof BaristaJob job) job.addOrder(order);
        events().fire(new OrderPlaced(order));
    }

    /** Open orders, oldest first. */
    public synchronized List<Order> getOrders() {
        orders.removeIf(o -> !o.isOpen());
        return List.copyOf(orders);
    }

    @Override
    public BuildingStatPanel buildPanel() {
        return new RestaurantPanel(this);
    }
}
