package game.engine.inventory.items.consumable.food;

import game.engine.colonist.Colonist;
import game.engine.inventory.items.Item;
import game.engine.inventory.items.ItemType;
import game.engine.inventory.items.consumable.Consumable;

import java.util.Map;

public class Muffin extends Item implements Consumable, PreparableCafe, Flavoured {

    // TODO author: placeholder flavours
    private static final FlavourProfile FLAVOUR = FlavourProfile.of(Map.of(Flavour.SWEETNESS, 70));

    @Override
    public FlavourProfile flavour() { return FLAVOUR; }

    public Muffin() {
        super("Muffin", 1, ItemType.FOOD);
    }

    @Override
    public void consume(Colonist colonist) {
        // per tick, for getTime() ticks (4 raw berries give -40 in all)
        colonist.modHunger(-getFilling() / getTime());
        colonist.modMood(1); // a small treat
    }

    @Override public int getTime()      { return 4; }
    @Override public int getFilling()   { return 48; }
    @Override public int getPrepTicks() { return 10; }
    @Override public int getPrice()     { return 10; }
    @Override public Item create()      { return new Muffin(); }

    @Override
    public Map<Class<? extends Item>, Integer> getIngredients() {
        return Map.of(Utopiberry.class, 4);
    }
}
