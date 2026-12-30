package game.engine.actions.colonistActions.workAction.woodCutting.woodCutMicros;

import java.util.concurrent.ThreadLocalRandom;
import game.engine.actions.colonistActions.genericMicroActions.MicroAction;
import game.engine.colonist.ActionManager;
import game.engine.event.events.EnviroDamageEvent;
import game.engine.event.timeline.Category;
import game.engine.event.timeline.Importance;
import game.engine.inventory.Delivery;
import game.engine.inventory.items.ItemStack;
import game.engine.map.tiles.EnviroSnapshot;
import game.engine.map.tiles.Tile;
import game.engine.colonist.topics.experience.WorldExperience;

/**
 * Chop the remembered tree, one chop per tick. Every chop that lands puts its wood into
 * {@code wood}, the woodcutter's delivery (carried in the colonist's inventory).
 * Stops when the load is full enough to take back, the tree falls or turns out to be gone,
 * or the shift is over.
 * The chop goes through the event bus (the colonist never touches the real map).
 */
public class ChopAction extends MicroAction {

    @Override
    public Category timelineCategory() { return Category.JOB; }

    private final EnviroSnapshot tree;
    private final Delivery wood;
    private final int loadSize;
    private boolean felled = false;

    /** @param loadSize stop chopping once more than this many pieces are being carried */
    public ChopAction(ActionManager colonist, EnviroSnapshot tree, Delivery wood, int loadSize) {
        super("Cutting " + tree.name(), colonist);
        this.tree = tree;
        this.wood = wood;
        this.loadSize = loadSize;
    }

    public boolean wasFelled() { return felled; }

    @Override
    public String timelineText() { return felled ? "felled " + tree.name() : "chopped at " + tree.name(); }

    @Override
    public Importance timelineImportance() { return felled ? Importance.PERSONAL : Importance.MINUTE; }

    @Override
    public boolean execute() {
        Tile here = colonistam.getCurrentTile();
        // Must be standing next to it
        if (here == null || Math.max(Math.abs(here.col - tree.coords().x()), Math.abs(here.row - tree.coords().y())) > 1) {
            return true;
        }
        if (!colonistam.status().getshouldWork()) return true; // shift over: take what's in hand back

        colonist.modEnergy(-1);
        // Usually one chop; their mood can waste the tick or get an extra one in. Separate hits: each gives its own wood
        for (int units = colonist.workUnits(ThreadLocalRandom.current()); units > 0; units--) {
            EnviroDamageEvent hit = new EnviroDamageEvent(tree.coords(), tree.id(), Math.max(1, colonist.getProductivity()));
            colonistam.getEventBus().environment().fire(hit);

            for (ItemStack s : hit.result().yield) wood.addItems(s.getItem(), s.getQuantity());
            if (hit.result().felled) {
                felled = true;
                // Felling a tree is doing something: a topic on that specific tree
                colonistam.experience(new WorldExperience.Felled(tree));
                return true;
            }
            if (hit.result().gone || wood.count() > loadSize) return true;
        }
        return false;
    }
}
