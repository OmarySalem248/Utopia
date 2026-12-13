package game.engine.actions.colonistActions.genericMicroActions.consumeActions;

import game.engine.actions.colonistActions.genericMicroActions.MicroAction;
import game.engine.colonist.ActionManager;
import game.engine.colonist.topics.Subject;
import game.engine.colonist.topics.Topic;
import game.engine.event.timeline.Category;
import game.engine.inventory.items.Item;
import game.engine.inventory.items.consumable.Consumable;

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
        // Eating something is doing something: a topic on that food
        colonistam.getMemory().getTopics().experience(Subject.of((Item) consumable), Topic.Source.DID, colonistam.getTime().tick());
        return true;
    }
}
