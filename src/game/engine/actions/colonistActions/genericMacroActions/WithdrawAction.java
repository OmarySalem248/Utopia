package game.engine.actions.colonistActions.genericMacroActions;

import game.engine.actions.colonistActions.genericMicroActions.MoveAction;
import game.engine.actions.queue.QueuedAction;
import game.engine.colonist.ActionManager;
import game.engine.colonist.mood.Emotion;
import game.engine.event.timeline.Category;
import game.engine.map.tiles.Tile;

/**
 * Too sad to face anyone: go home and stay in until the worst has passed or time is up. Going to bed meanwhile is
 * fine; it picks up again when they wake.
 */
public class WithdrawAction extends MacroAction {

    /** Sadness below this and they come back out. TODO author: placeholder */
    public static final int BETTER = 50;

    private final long until;

    public WithdrawAction(ActionManager colonist, long until) {
        super("Keeping to themselves", colonist);
        this.until = until;
    }

    @Override public Category timelineCategory() { return Category.HEALTH; }
    @Override public String timelineText() { return "is facing the world again"; }

    @Override
    public void updateQueue() {
        Tile home = colonistam.getFirstTile(colonist.getDwelling());
        if (home == null || colonistam.getTime().tick() >= until
                || colonist.getMood().level(Emotion.SADNESS) < BETTER) {
            setComplete(true);
            return;
        }
        if (!colonistam.getCurrentTile().same(home.getCoords()) && !getMicroQueue().isQueued(MoveAction.class)) {
            queueAction(new QueuedAction(new MoveAction(colonistam, home.getCoords()), 30, false, true));
        }
    }
}
