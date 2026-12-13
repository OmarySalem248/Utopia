package game.engine.colonist.desires;

import game.engine.actions.colonistActions.genericMacroActions.MacroAction;
import game.engine.actions.colonistActions.genericMacroActions.ShopAction;
import game.engine.buildings.BuildingType;
import game.engine.buildings.Dwelling;
import game.engine.colonist.ActionManager;
import game.engine.colonist.mind.Ref;
import game.engine.economy.PriceList;
import game.engine.inventory.Inventory;
import game.engine.inventory.items.Item;
import game.engine.inventory.items.ItemStack;
import game.engine.inventory.items.furniture.Furniture;
import game.engine.inventory.items.furniture.WoodenChair;
import game.engine.inventory.items.furniture.WoodenTable;
import game.engine.map.tiles.BuildingSnapshot;
import game.engine.map.tiles.MemoryTile;

import java.util.EnumSet;
import java.util.List;
import java.util.function.Supplier;

/** Their home is short of a piece of furniture: buy one at an Internal Market and bring it home. */
public class FurnishHomeDesire extends Desire {

    /** A piece every home wants some of: how many, and how pressing. */
    public record Want(Class<? extends Furniture> piece, Supplier<? extends Furniture> make, boolean perResident, int baseUrgency) {
        public int wanted(int residents) { return perResident ? residents : 1; }
    }

    /** One table per house, one chair per resident. */
    public static final List<Want> HOME_WANTS = List.of(
            new Want(WoodenTable.class, WoodenTable::new, false, 20),
            new Want(WoodenChair.class, WoodenChair::new, true, 15));

    private static final int GROWTH_PER_DAY = 10;

    private final Want want;
    private final Ref subject; // the piece wanted, as an item Ref

    public FurnishHomeDesire(Want want, long noticedTick) {
        super(noticedTick);
        this.want = want;
        this.subject = Ref.item(want.make().get());
    }

    @Override public Ref subject() { return subject; }

    public Class<? extends Furniture> getPiece() { return want.piece(); }

    public static String keyFor(Want want) { return "furnish:" + want.piece().getSimpleName(); }

    @Override public String key() { return keyFor(want); }
    @Override public String describe() { return "a " + want.make().get().getName() + " for their home"; }
    @Override protected int baseUrgency() { return want.baseUrgency(); }
    @Override protected int growthPerDay() { return GROWTH_PER_DAY; }

    /** Short of it, going by what they last saw at home. */
    @Override
    public boolean stillWanted(ActionManager am) {
        Dwelling home = am.getColonist().getDwelling();
        if (home == null) return false;
        Inventory seen = rememberedContents(am);
        if (seen == null) return true;
        return count(seen, want.piece()) < want.wanted(home.getResidentCount());
    }

    @Override
    protected Blocker currentBlocker(ActionManager am) {
        if (am.getMemoryMap().nearestBuilding(EnumSet.of(BuildingType.MARKET), am.getCurrentTile().getCoords()) == null) {
            return new Blocker.NeedsBuilding(BuildingType.MARKET);
        }
        int price = PriceList.price(want.piece());
        if (am.getColonist().getWallet().getBalance() < price) return new Blocker.NeedsCredits(price);
        return null;
    }

    @Override
    public MacroAction pursue(ActionManager am) {
        return new ShopAction(am, this, want.piece());
    }

    /** What they remember being in their home, or null if they've never looked. */
    static Inventory rememberedContents(ActionManager am) {
        BuildingSnapshot snap = homeSnapshot(am);
        return snap != null && snap.hasInventoryData() ? snap.getInventory() : null;
    }

    /** Their memory of their own home, or null. */
    static BuildingSnapshot homeSnapshot(ActionManager am) {
        Dwelling home = am.getColonist().getDwelling();
        if (home == null || home.getRealCoords() == null) return null;
        MemoryTile tile = am.getMemoryMap().getTile(home.getRealCoords());
        return tile != null ? tile.getSnap() : null;
    }

    static int count(Inventory inv, Class<? extends Item> cls) {
        return inv.getByClass(cls).stream().mapToInt(ItemStack::getQuantity).sum();
    }
}
