package game.engine.actions.colonistActions.workAction.cafe;

import game.engine.actions.colonistActions.genericMacroActions.FetchAction;
import game.engine.actions.colonistActions.genericMicroActions.MoveAction;
import game.engine.actions.colonistActions.genericMicroActions.consumeActions.ConsumeAction;
import game.engine.colonist.HungerLevel;
import game.engine.event.GameEvent;
import game.engine.event.GameEventType;
import game.engine.event.events.OrderPlacedEvent;
import game.engine.event.events.SaleEvent;
import game.engine.inventory.items.consumable.Consumable;
import game.engine.inventory.items.consumable.food.Preparable;
import game.engine.actions.colonistActions.workAction.WorkAction;
import game.engine.actions.queue.QueuedAction;
import game.engine.buildings.Order;
import game.engine.buildings.Restaurant;
import game.engine.colonist.ActionManager;
import game.engine.colonist.ColonistAvatar;
import game.engine.colonist.career.job.BaristaJob;
import game.engine.colonist.memory.search.ClassSearch;
import game.engine.inventory.items.Item;
import game.engine.inventory.items.ItemStack;
import game.engine.map.tiles.Coords;

import java.util.Map;

/**
 * Barista's work:
 * 0. orders first (even after the shift ends): prepare the oldest, hand it over when it's ready;
 * 1. report to the assigned restaurant;
 * 1b. no orders and hungry: order themselves a free staff meal (chosen with the menu's chooseFor), make it, eat it;
 * 2. read the menu's ingredient targets and fetch whatever the restaurant is short of, one
 *    ingredient at a time (skipping ones whose last search came up empty);
 * 3. otherwise wait for customers (serving orders comes later).
 * Stock targets above what the restaurant can hold just stop at full: FetchAction carries the rest back.
 */
public class BaristaAction extends WorkAction {

    private boolean reported = false;
    private FetchAction fetch = null;

    public BaristaAction(ActionManager colonist) {
        super("Going to the cafe", colonist);
    }

    private Restaurant restaurant() {
        return colonist.getAssignedBuilding() instanceof Restaurant r ? r : null;
    }

    @Override
    public void updateQueue() {
        Restaurant restaurant = restaurant();
        if (restaurant == null) {
            setComplete(true);
            return;
        }
        if (fetch != null) {
            if (!fetch.getComplete()) return;
            fetch = null;
        }
        if (getMicroQueue().isQueued(MoveAction.class) || getMicroQueue().isQueued(PrepareAction.class)
                || getMicroQueue().isQueued(ConsumeAction.class)) return;

        // Orders first, even past the end of the shift: nobody is left waiting
        Order next = job() != null ? job().nextOrder() : null;
        if (next != null) {
            switch (next.getState()) {
                case WAITING -> queueAction(new QueuedAction(new PrepareAction(colonistam, next), 50, true, false));
                case READY -> handOver(restaurant, next);
                default -> {} // PREPARING with no PrepareAction (lost): the customer's patience cancels it
            }
            if (next.getState() != Order.State.PREPARING) setName("Serving " + next.getCustomer().getName());
            return;
        }
        if (!colonistam.status().getshouldWork()) return; // nothing in hand: the shift can end

        Coords cafe = restaurant.getRealCoords();
        if (!reported) {
            if (!colonistam.getCurrentTile().same(cafe)) {
                setName("Going to the cafe");
                queueAction(new QueuedAction(new MoveAction(colonistam, cafe, false), 10, true, true));
                return;
            }
            reported = true;
        }

        // No customers and hungry: make themselves something, free, chosen like any customer's order
        if (colonist.getHungerLevel().compareTo(HungerLevel.HUNGRY) >= 0
                && colonistam.getCurrentTile().getBuilding() == restaurant) {
            Preparable meal = restaurant.chooseFor(colonist, true);
            if (meal != null) {
                setName("Making themselves a " + ((Item) meal).getName());
                colonistam.getEventBus().fire(new GameEvent<>(GameEventType.ORDER_PLACED,
                        new OrderPlacedEvent(new Order(restaurant, colonist, colonist, meal))));
                return; // the order lands in their own job and is made like any other
            }
        }

        for (Map.Entry<Class<? extends Item>, Integer> target : restaurant.getMenu().ingredientTargets().entrySet()) {
            Class<? extends Item> ingredient = target.getKey();
            int missing = target.getValue() - count(restaurant, ingredient);
            if (missing <= 0 || colonistam.getMemory().isClassOnCooldown(ingredient, now())) continue;
            setName("Fetching " + ingredient.getSimpleName());
            fetch = new FetchAction(colonistam, new ClassSearch(missing, cafe, cafe, ingredient), cafe, restaurant.getInv());
            queueAction(new QueuedAction(fetch, 30, true, false));
            return;
        }

        if (!colonistam.getCurrentTile().same(cafe)) {
            queueAction(new QueuedAction(new MoveAction(colonistam, cafe, false), 10, true, true));
            return;
        }
        setName("Waiting for customers");
    }

    private BaristaJob job() {
        return colonist.getJob() instanceof BaristaJob j ? j : null;
    }

    /** Hand the food to the customer if they're still here; otherwise it goes on the restaurant's shelf. */
    private void handOver(Restaurant restaurant, Order order) {
        if (order.getCustomer() == colonist) { // their own staff meal: eat it on the spot
            if (order.deliver()) {
                Item food = order.takeFood();
                setName("Eating " + food.getName());
                queueAction(new QueuedAction(new ConsumeAction(colonistam, (Consumable) food), 30, true, false));
            }
            return;
        }
        for (ColonistAvatar other : colonistam.getAvatar().inReach()) {
            if (other.getCurrentTile().getBuilding() != restaurant) continue;
            if (other.getColonist() == order.getCustomer() && order.deliver()) {
                int paid = order.takePayment();
                if (paid > 0) colonistam.getEventBus().fire(new GameEvent<>(GameEventType.SALE, new SaleEvent(
                        paid, restaurant.getSplit(), colonist, ((Item) order.getItem()).getName() + " at " + restaurant.getName())));
                return;
            }
        }
        order.cancel(); // customer gone (or cancelled meanwhile): the food stays in the restaurant
    }

    private static int count(Restaurant restaurant, Class<? extends Item> ingredient) {
        return restaurant.getInv().getByClass(ingredient).stream().mapToInt(ItemStack::getQuantity).sum();
    }

    private int now() {
        return colonistam.getTime() != null ? colonistam.getTime().tick() : 0;
    }

    /** Not while carrying ingredients (they'd be lost) or with orders still to serve. */
    @Override
    public boolean canStopNow() {
        return (fetch == null || !fetch.isCarrying()) && (job() == null || !job().hasOpenOrders());
    }
}
