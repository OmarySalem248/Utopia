package game.engine.inventory;

import game.engine.inventory.items.Item;
import game.engine.inventory.items.ItemStack;
import game.engine.inventory.items.ItemType;

import game.engine.inventory.Delivery;

import java.util.*;

public class Inventory {
    private final List<ItemStack> stacks = new ArrayList<>();
    private float maxWeight;
    private float currentWeight = 0;

    // Tracks item types currently claimed for outbound transport
    private final Set<ItemType> claimedForTransport = new HashSet<>();

    // Work deliveries — separate from personal inventory
    private final List<Delivery> deliveries = new ArrayList<>();

    private final List<Inventory> partitions = new ArrayList<>();
    private boolean transportInProgress = false;
    private Runnable onChange;

    /** Called after every add, remove or take that changed something (under this inventory's lock). */
    public void setOnChange(Runnable onChange) { this.onChange = onChange; }
    private void changed() { if (onChange != null) onChange.run(); }

    public void addDelivery(Delivery delivery)       { deliveries.add(delivery); }
    public void removeDelivery(Delivery delivery)    { deliveries.remove(delivery); }
    public List<Delivery> getDeliveries()            { return deliveries; }
    public boolean hasDeliveries()                   { return !deliveries.isEmpty(); }

    /** Find a delivery going to a specific destination inventory. */
    public Delivery getDeliveryFor(Inventory destination) {
        return deliveries.stream()
                .filter(d -> d.getDestination() == destination)
                .findFirst()
                .orElse(null);
    }

    public Inventory(float maxWeight) {
        this.maxWeight = maxWeight;
    }
    public Inventory() {
    }

    public void setMaxWeight(int max){
        this.maxWeight = max;
    }


    // -------------------------------------------------------------------------
    // Core operations
    // -------------------------------------------------------------------------

    /** Add items — returns how many were actually added (may be limited by weight). */
    public synchronized int add(Item item, int quantity) {
        float weightPerItem = item.getWeight();
        int canFit = (int) ((maxWeight - currentWeight) / weightPerItem);
        int toAdd  = Math.min(quantity, canFit);
        if (toAdd <= 0) return 0;

        Optional<ItemStack> existing = find(item);
        if (existing.isPresent()) {
            existing.get().add(toAdd);
        } else {
            stacks.add(new ItemStack(item, toAdd));
        }
        currentWeight += weightPerItem * toAdd;
        changed();
        return toAdd;
    }

    /** Remove items — returns true if successful. */
    public synchronized boolean remove(Item item, int quantity) {
        Optional<ItemStack> existing = find(item);
        if (existing.isEmpty()) return false;
        ItemStack stack = existing.get();
        if (stack.getQuantity() < quantity) return false;
        stack.remove(quantity);
        currentWeight -= item.getWeight() * quantity;
        if (stack.isEmpty()) stacks.remove(stack);
        changed();
        return true;
    }

    /**
     * Take up to {@code quantity} items out of a specific stack held by this inventory.
     * Keeps currentWeight in sync and drops the stack once empty.
     * Always use this (or remove) instead of mutating a stack from getStacks() directly,
     * otherwise the inventory's weight never goes down and it eventually refuses all adds.
     * @return how many were actually taken
     */
    public synchronized int take(ItemStack stack, int quantity) {
        if (!stacks.contains(stack)) return 0;
        int taken = Math.min(Math.max(quantity, 0), stack.getQuantity());
        if (taken > 0) {
            stack.remove(taken);
            currentWeight -= stack.getItem().getWeight() * taken;
        }
        if (stack.isEmpty()) stacks.remove(stack);
        if (taken > 0) changed();
        return taken;
    }

    /** How many of this item would fit by weight right now. */
    public int canFit(Item item) {
        if (item.getWeight() <= 0) return Integer.MAX_VALUE;
        return Math.max(0, (int) ((maxWeight - currentWeight) / item.getWeight()));
    }

    public synchronized boolean hasItem(Item item, int quantity) {
        return find(item).map(s -> s.getQuantity() >= quantity).orElse(false);
    }

    public synchronized boolean hasType(ItemType type) {
        return stacks.stream().anyMatch(s -> s.getItem().getType() == type && !s.isEmpty());
    }
    public synchronized boolean hasClass(Class<? extends Item> itemclass) {
        return stacks.stream().anyMatch(s -> s.getItem().getClass() == itemclass && !s.isEmpty());
    }

    public synchronized List<ItemStack> getByType(ItemType type) {
        return stacks.stream()
                .filter(s -> s.getItem().getType() == type && !s.isEmpty())
                .toList();
    }

    public synchronized boolean hasAny(Class<?> itemClass) {
        return stacks.stream().anyMatch(s -> itemClass.isInstance(s.getItem()) && !s.isEmpty());
    }
    public synchronized boolean hasItem(Class<? extends Item> itemClass, int quantity) {
        return stacks.stream()
                .filter(s -> s.getItem().getClass() == itemClass)
                .mapToInt(ItemStack::getQuantity)
                .sum() >= quantity;
    }

    public synchronized List<ItemStack> getByClass(Class<? extends Item> itemClass) {
        return stacks.stream()
                .filter(s -> s.getItem().getClass() == itemClass)
                .toList();
    }

    // -------------------------------------------------------------------------
    // Transport claim system
    // -------------------------------------------------------------------------

    /** Claim an item type for outbound transport — returns false if already claimed. */


    public boolean claimTransport() {
        if (transportInProgress) return false;
        transportInProgress = true;
        return true;
    }

    /** Release a transport claim — called once goods are successfully delivered. */
    public void releaseTransportClaim() { transportInProgress = false; }

    public boolean isClaimedForTransport(ItemType type) {
        return claimedForTransport.contains(type);
    }

    /**
     * Returns true if this inventory has items of this type that aren't
     * already claimed for transport by another colonist.
     */
    public boolean hasAvailableType(ItemType type) {
        return hasType(type) && !isClaimedForTransport(type);
    }

    // -------------------------------------------------------------------------
    // Accessors
    // -------------------------------------------------------------------------

    public List<ItemStack> getStacks()  { return stacks; }
    /** Copy of the stack list, safe to iterate while other colonist threads add/remove. */
    public synchronized List<ItemStack> stacksCopy() { return new ArrayList<>(stacks); }
    public float getCurrentWeight()     { return currentWeight; }
    public float getMaxWeight()         { return maxWeight; }
    public boolean isFull()             { return currentWeight >= maxWeight; }
    public boolean isEmpty()            { return stacks.isEmpty(); }

    private Optional<ItemStack> find(Item item) {
        return stacks.stream()
                .filter(s -> s.getItem().getClass() == item.getClass())
                .findFirst();
    }

    public boolean addPartition(Inventory partition) {
        if(getCurrentWeight() + partition.getMaxWeight() <= getMaxWeight()){
            partitions.add(partition);
            return true;
        }
        return false;

    }

    public synchronized Inventory snapshot() {
        Inventory inventorycopy = new Inventory(maxWeight); // a weightless copy rejects every add
        for(ItemStack stack: stacks){
            inventorycopy.add(stack.getItem(),stack.getQuantity());
        }
        return inventorycopy;
    }
}