package game.engine.inventory.items.consumable.food;

import game.engine.colonist.Colonist;
import game.engine.inventory.items.consumable.Consumable;
import game.engine.inventory.items.Item;
import game.engine.inventory.items.ItemType;

import java.util.Map;

public class UtopiaBar extends Item implements Consumable, Flavoured {

    // TODO author: placeholder flavours
    private static final FlavourProfile FLAVOUR = FlavourProfile.of(Map.of(Flavour.SWEETNESS, 40, Flavour.SAVOURINESS, 40));

    @Override
    public FlavourProfile flavour() { return FLAVOUR; }

    public UtopiaBar() {
        super("UtopiaBar", 2, ItemType.FOOD);
    }

    @Override
    public void consume(Colonist colonist) {
        colonist.modHunger(-10);
    }

    @Override
    public int getTime() {
        return 4;
    }
}
