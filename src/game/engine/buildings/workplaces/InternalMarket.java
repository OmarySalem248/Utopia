package game.engine.buildings.workplaces;

import game.engine.buildings.BuildingType;
import game.engine.buildings.SellOrder;
import game.engine.colonist.Colonist;
import game.engine.economy.PriceList;
import game.engine.economy.SaleSplit;
import game.engine.inventory.Inventory;
import game.engine.inventory.items.Item;
import game.engine.inventory.items.ItemStack;
import game.engine.inventory.items.resources.Stone;
import game.engine.inventory.items.resources.Wood;

import java.util.List;

/**
 * A market where Utopians buy the player's goods. A trader stocks the shelves with what the player
 * has put up for sale; Utopians come over and buy one item at a time at the {@link PriceList} price,
 * paid from their wallet (see {@code ShopAction}). Each sale is divided by this market's split.
 */
public class InternalMarket extends Market {

    public InternalMarket() {
        super("Internal Market", 2, 500, BuildingType.MARKET, SaleSplit.internalMarketDefault());
    }

    @Override
    public void setNeededRes() {
        addNeededRes(new Wood(), 70);
        addNeededRes(new Stone(), 70);
    }

    @Override
    public int buyerPrice(Class<? extends Item> itemClass) {
        return PriceList.price(itemClass);
    }

    /** Whether one {@code itemClass} is on the shelf and up for sale right now. */
    public synchronized boolean hasForSale(Class<? extends Item> itemClass) {
        return openOrderFor(itemClass) != null && getInv().hasItem(itemClass, 1);
    }

    /**
     * {@code customer} buys one {@code itemClass}: it must be up for sale and on the shelf, and their
     * wallet must cover the price. Returns the item (now theirs), or null with nothing changed.
     * The caller fires the SaleEvent for {@link #buyerPrice}.
     */
    public synchronized Item buy(Colonist customer, Class<? extends Item> itemClass) {
        SellOrder order = openOrderFor(itemClass);
        if (order == null) return null;
        int price = buyerPrice(itemClass);
        Inventory inv = getInv();
        Item item;
        synchronized (inv) {
            List<ItemStack> stacks = inv.getByClass(itemClass);
            if (stacks.isEmpty()) return null;
            ItemStack stack = stacks.getFirst();
            item = stack.getItem();
            if (!customer.getWallet().trySpend(price, "bought a " + item.getName() + " at the " + getType())) return null;
            inv.take(stack, 1);
        }
        order.addSold(1);
        return item;
    }
}
