package game.engine.buildings;

import game.engine.buildings.events.OrderServed;
import game.engine.colonist.Colonist;
import game.engine.inventory.items.Item;
import game.engine.inventory.items.consumable.food.Preparable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One customer's order at a restaurant: what they asked for and who is making it.
 * The customer and the barista may tick on different clock threads, so every state change is
 * synchronized: a cancel and a hand-over can't both win.
 */
public class Order {

    public enum State { WAITING, PREPARING, READY, DELIVERED, CANCELLED }

    private final Restaurant restaurant;
    private final Colonist customer;
    private final Colonist barista;
    private final Preparable item;
    private final Map<Item, Integer> ingredients = new LinkedHashMap<>(); // taken from the restaurant
    private State state = State.WAITING;
    private Item food; // made, not yet eaten
    private int payment = 0; // the customer's credits, held until the hand-over (refunded on cancel)

    public Order(Restaurant restaurant, Colonist customer, Colonist barista, Preparable item) {
        this.restaurant = restaurant;
        this.customer = customer;
        this.barista = barista;
        this.item = item;
    }

    public Restaurant getRestaurant() { return restaurant; }
    public Colonist getCustomer()     { return customer; }
    public Colonist getBarista()      { return barista; }
    public Preparable getItem()       { return item; }
    public synchronized State getState() { return state; }

    /** Open: still to be made or handed over. */
    public synchronized boolean isOpen() {
        return state == State.WAITING || state == State.PREPARING || state == State.READY;
    }

    synchronized void addIngredient(Item ingredient, int quantity) {
        ingredients.merge(ingredient, quantity, Integer::sum);
    }

    /** A staff meal: the barista made it for themselves, free. */
    public boolean isFree() { return customer == barista; }

    /** Holds the customer's payment until the food is handed over. */
    synchronized void holdPayment(int credits) { payment = credits; }

    /** The held payment, once delivered (then it's gone from the order); 0 otherwise. */
    public synchronized int takePayment() {
        if (state != State.DELIVERED) return 0;
        int p = payment;
        payment = 0;
        return p;
    }

    /** The barista starts making it; false if it was cancelled meanwhile. */
    public synchronized boolean startPreparing() {
        if (state != State.WAITING) return false;
        state = State.PREPARING;
        return true;
    }

    /** Made: the food waits on the counter for the hand-over. False if it was cancelled meanwhile. */
    public synchronized boolean ready() {
        if (state != State.PREPARING) return false;
        food = item.create();
        state = State.READY;
        return true;
    }

    /** Handed over: the customer can take the food. False if it was cancelled meanwhile. */
    public boolean deliver() {
        synchronized (this) {
            if (state != State.READY) return false;
            state = State.DELIVERED;
        }
        restaurant.events().fire(new OrderServed(this)); // outside the lock: handlers may read the order
        return true;
    }

    /** The customer takes the delivered food (once); null otherwise. */
    public synchronized Item takeFood() {
        if (state != State.DELIVERED || food == null) return null;
        Item taken = food;
        food = null;
        return taken;
    }

    /**
     * The customer gives up. Not started: the ingredients go back to the restaurant.
     * Made already: the food is left in the restaurant. False if it was already handed over.
     */
    public synchronized boolean cancel() {
        switch (state) {
            case WAITING -> ingredients.forEach((ingredient, n) -> restaurant.getInv().add(ingredient, n));
            case READY -> restaurant.getInv().add(food, 1);
            case PREPARING -> {} // the barista's ready() fails and leaves the food in the restaurant
            case DELIVERED, CANCELLED -> { return false; }
        }
        if (payment > 0) customer.getWallet().add(payment, "refund for " + ((Item) item).getName());
        payment = 0;
        food = null;
        state = State.CANCELLED;
        return true;
    }

    @Override
    public String toString() {
        return customer.getName() + ": " + ((Item) item).getName() + " (" + getState() + ")";
    }
}
