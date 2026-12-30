package game.engine.actions.colonistActions.workAction.mining.mineMicros;

import java.util.concurrent.ThreadLocalRandom;
import game.engine.actions.colonistActions.genericMicroActions.MicroAction;
import game.engine.colonist.ActionManager;
import game.engine.colonist.memory.MineMemory;
import game.engine.event.timeline.Category;
import game.engine.event.timeline.Importance;
import game.engine.event.events.MineDamageEvent;
import game.engine.inventory.Delivery;
import game.engine.inventory.items.ItemStack;
import game.engine.mine.MineCoords;
import game.engine.mine.MineTile;

/**
 * One hit on a mine tile (one tick). Every hit takes as many of the tile's items as the miner's
 * mining ability (basic miners: 1) into {@code goods}, the miner's delivery (carried in their
 * inventory), so every miner working a tile collects as they go, not just the one who breaks it.
 * The hit that breaks the tile also takes whatever is left on it.
 * The miner macro queues one of these each tick while mining.
 * Hits go through the event bus (the miner never touches the MineMap).
 */
public class MineAction extends MicroAction {

    @Override
    public Category timelineCategory() { return Category.JOB; }

    private final MineCoords target;
    private final Delivery goods;
    private final MineMemory mine;
    private boolean broken = false;

    public MineAction(ActionManager colonist, MineCoords target, Delivery goods) {
        super("Mining", colonist);
        this.target = target;
        this.goods = goods;
        this.mine = colonist.getMemory().getMineMemory();
    }

    public boolean wasBroken() { return broken; }

    @Override
    public String timelineText() { return broken ? "broke through a rock face" : "swung a pickaxe"; }

    @Override
    public Importance timelineImportance() { return broken ? Importance.PERSONAL : Importance.MINUTE; }

    @Override
    public boolean execute() {
        MineCoords pos = mine.getPosition();
        if (pos == null || !pos.isNextTo(target)) return true; // must stand next to it
        if (!colonistam.status().getshouldWork()) return true;  // shift over

        colonist.modEnergy(-1);
        int units = colonist.workUnits(ThreadLocalRandom.current()); // usually 1, give or take their mood
        if (units == 0) return true; // a wasted swing
        // Damage and take together, so a tile still gives one item per point of its health
        MineDamageEvent hit = new MineDamageEvent(target, units * MineTile.BASIC_MINER_DAMAGE, units * colonist.getMiningAbility());
        colonistam.getEventBus().mine().fire(hit);

        if (hit.result().gone) {
            mine.noteCave(target); // someone else mined it out: now seen
            return true;
        }
        for (ItemStack s : hit.result().drops) goods.addItems(s.getItem(), s.getQuantity());
        if (hit.result().broken) {
            mine.recordMined(target, pos);
            broken = true;
        }
        return true;
    }
}
