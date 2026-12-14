package game.engine.actions.colonistActions.genericMicroActions.consumeActions;

import game.engine.actions.colonistActions.genericMicroActions.MicroAction;
import game.engine.colonist.ActionManager;
import game.engine.event.timeline.Category;
import game.engine.inventory.items.Item;
import game.engine.inventory.items.consumable.Consumable;
import game.engine.colonist.topics.experience.FoodExperience;

public class ConsumeAction  extends MicroAction {

    @Override
    public Category timelineCategory() { return Category.HEALTH; }

    private int timetocon;

    private Consumable consumable;

    public ConsumeAction(ActionManager colonist, Consumable consumable) {
        super("Consume", colonist);
        this.consumable = consumable;
        this.timetocon = consumable.getTime();
    }

    @Override
    public String timelineText() { return "ate " + ((Item) consumable).getName(); }

    @Override
    public boolean execute() {
        this.timetocon --;
        consumable.consume(colonist);
        if (timetocon != 0) return false;
        // Eating something is doing something: a topic on that food, and an opinion from their taste
        colonistam.experience(new FoodExperience.Ate((Item) consumable));
        return true;
    }
}
