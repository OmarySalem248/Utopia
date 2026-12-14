package game.engine.inventory.items.consumable.food;

import game.engine.colonist.Colonist;
import game.engine.inventory.items.Item;
import game.engine.inventory.items.ItemType;
import game.engine.inventory.items.consumable.Consumable;

import java.util.Map;

public class Smoothie extends Item implements Consumable, PreparableCafe, Flavoured {

    // TODO author: placeholder flavours
    private static final FlavourProfile FLAVOUR = FlavourProfile.of(Map.of(Flavour.SWEETNESS, 50, Flavour.SOURNESS, 40));

    @Override
    public FlavourProfile flavour() { return FLAVOUR; }

    public Smoothie() {
        super("Smoothie", 1, ItemType.FOOD);
    }

    @Override
    public void consume(Colonist colonist) {
        // per tick, for getTime() ticks (3 raw berries give -30 in all)
        colonist.modHunger(-getFilling() / getTime());
    }

    @Override public int getTime()      { return 3; }
    @Override public int getFilling()   { return 36; }
    @Override public int getPrepTicks() { return 7; }
    @Override public int getPrice()     { return 5; }
    @Override public Item create()      { return new Smoothie(); }

    @Override
    public Map<Class<? extends Item>, Integer> getIngredients() {
        return Map.of(Utopiberry.class, 3);
    }
}
