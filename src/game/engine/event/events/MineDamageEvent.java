package game.engine.event.events;

import game.engine.event.domain.MineEvent;
import game.engine.inventory.items.ItemStack;
import game.engine.mine.MineCoords;

import java.util.List;

/**
 * A miner hits the mine tile at {@code target} and, if {@code take} > 0, takes that many of its
 * items. The MineMap fills in {@code result}.
 */
public record MineDamageEvent(MineCoords target, int damage, int take, Result result) implements MineEvent {

    public MineDamageEvent(MineCoords target, int damage, int take) {
        this(target, damage, take, new Result());
    }

    public MineDamageEvent(MineCoords target, int damage) {
        this(target, damage, 0);
    }

    public static class Result {
        /** The tile was already mined out (by someone else, since this miner last saw it). */
        public boolean gone = false;
        /** This hit broke the tile. True for exactly one hitter. */
        public boolean broken = false;
        /** Items this hit took: {@code take} of them, plus whatever was left if it broke the tile. */
        public List<ItemStack> drops = List.of();
    }
}
