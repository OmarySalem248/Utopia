package game.engine.actions.colonistActions.workAction.crafting;

import java.util.concurrent.ThreadLocalRandom;
import game.engine.buildings.events.CraftOrderProgress;
import game.engine.actions.colonistActions.genericMicroActions.MicroAction;
import game.engine.buildings.workplaces.Workshop;
import game.engine.colonist.ActionManager;
import game.engine.crafting.CraftOrder;
import game.engine.event.timeline.Category;

/**
 * An engineer making one unit of an order at their workshop. The inputs are taken out when it
 * starts; the output goes into the workshop's inventory when it's done, even if the order was
 * cancelled meanwhile (it's stock like any other).
 */
public class CraftAction extends MicroAction {

    @Override
    public Category timelineCategory() { return Category.JOB; }

    private final Workshop workshop;
    private final CraftOrder order;
    private int ticksLeft;
    private boolean started = false;

    public CraftAction(ActionManager colonist, Workshop workshop, CraftOrder order) {
        super("Making a " + order.getRecipe().getName(), colonist);
        this.workshop = workshop;
        this.order = order;
        this.ticksLeft = workshop.craftTicks(order.getRecipe());
    }

    @Override
    public boolean execute() {
        if (!started) {
            if (!order.isOpen() || !workshop.takeInputsFor(order.getRecipe())) return true; // nothing to do
            started = true;
        }
        ticksLeft -= colonist.workUnits(ThreadLocalRandom.current()); // their mood speeds it up or slows it down
        if (ticksLeft > 0) return false;
        // shortcut: if the workshop filled up meanwhile the unit is lost; recipes so far weigh no more than their inputs
        workshop.getInv().add(order.getRecipe().make(), 1);
        order.addMade(1);
        workshop.events().fire(new CraftOrderProgress(order));
        return true;
    }
}
