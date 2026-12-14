package game.engine.inventory.items.consumable.food;

import game.engine.colonist.Colonist;
import game.engine.inventory.items.consumable.Consumable;
import game.engine.inventory.items.Item;
import game.engine.inventory.items.ItemType;

import java.util.Map;

public class Utopiberry extends Item implements Consumable, Flavoured {

    // TODO author: placeholder flavours
    private static final FlavourProfile FLAVOUR = FlavourProfile.of(Map.of(Flavour.SWEETNESS, 60, Flavour.SOURNESS, 30));

    @Override
    public FlavourProfile flavour() { return FLAVOUR; }

    public Utopiberry() {

        super("UtopiBerry", 2, ItemType.FOOD);

    }

    @Override
    public void consume(Colonist colonist) {
        colonist.modHunger(-2);


    }

    @Override
    public int getTime() {
        return 5;
    }
}
