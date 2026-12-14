package game.engine.colonist.drives;

import game.engine.actions.interactions.InteractAction;
import game.engine.actions.interactions.InteractionChooser;
import game.engine.actions.queue.QueuedAction;
import game.engine.buildings.Building;
import game.engine.colonist.ActionManager;
import game.engine.colonist.Colonist;
import game.engine.colonist.ColonistAvatar;
import game.engine.relationships.Relationship;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Company: start an interaction with someone awake within reach (same building, or both outdoors). What kind is up to
 * {@link InteractionChooser}; how often a pair talks is up to their Relationship's cooldown.
 * <p>
 * Event-driven rather than scanning every tick. Who is in reach is kept up to date as people move
 * ({@link ColonistAvatar#inReach()}). Each tick the drive only looks at:
 * <ul>
 *   <li>newcomers (someone just came into reach), or</li>
 *   <li>everyone in reach when the next one could be free has come round: the earliest cooldown, someone's
 *       conversation ending, their own conversation ending, or at the latest every {@link #RECHECK_TICKS}
 *       (for what nothing announces, such as someone waking up).</li>
 * </ul>
 * Only what the Utopian can see goes into it: whether the other is awake, in the same place and already talking,
 * and their own side of the relationship. Never the other's social battery.
 */
public final class SocialDrive implements Drive {

    /** Look at everyone in reach at least this often. TODO author: placeholder */
    public static final int RECHECK_TICKS = 15;

    private long nextLook = Long.MIN_VALUE;
    private boolean wasTalking = false;

    @Override
    public boolean consider(TickContext ctx) {
        ActionManager am = ctx.am;
        Colonist me = ctx.colonist;
        ColonistAvatar body = am.getAvatar();
        if (me.isInteractingAt(ctx.tick)) {
            wasTalking = true;
            return false;
        }

        List<ColonistAvatar> candidates;
        if (wasTalking || ctx.tick >= nextLook) {
            wasTalking = false;
            body.clearNewcomers();
            candidates = body.inReach();
            nextLook = ctx.tick + RECHECK_TICKS;
        } else {
            candidates = body.takeNewcomers();
            if (candidates.isEmpty()) return false;
        }

        Building here = am.getCurrentTile() != null ? am.getCurrentTile().getBuilding() : null;
        for (ColonistAvatar other : candidates) {
            // Walls between: only someone in the same building, or both outdoors (null == null)
            if (other.getStatus().getIsAsleep() || other.getCurrentTile().getBuilding() != here) continue;
            Colonist them = other.getColonist();
            // Already talking to someone: look again when that's due to end
            if (them.isInteractingAt(ctx.tick)) {
                nextLook = Math.min(nextLook, them.getInteractingUntil());
                continue;
            }
            // Their own battery (or knowing the other is family): nothing to do until it recharges
            if (!me.canInteractWith(them)) continue;
            boolean coworkers = here != null && me.getAssignedBuilding() == here && them.getAssignedBuilding() == here;
            long ready = readyAt(me, them, coworkers);
            if (ready > ctx.tick) {
                nextLook = Math.min(nextLook, ready);
                continue;
            }
            InteractAction chat = InteractionChooser.choose(new InteractionChooser.Situation(
                    me, them, coworkers, present(body), ThreadLocalRandom.current()));
            if (chat.claim(ctx.tick)) {
                am.getQueue().add(new QueuedAction(chat, Priority.SOCIAL, true, true));
                return false; // one conversation at a time
            }
            // Not this time (the pick has a longer cooldown, or they got busy): the next look tries again
        }
        return false;
    }

    /** Everyone within reach: who can't be gossiped about. */
    private static List<Colonist> present(ColonistAvatar body) {
        List<Colonist> present = new ArrayList<>();
        for (ColonistAvatar a : body.inReach()) present.add(a.getColonist());
        return present;
    }

    /** When this Utopian could next interact with {@code them}, by their own side of the relationship. */
    private static long readyAt(Colonist me, Colonist them, boolean coworkers) {
        Relationship rel = me.getRelationships().get(them);
        return rel == null ? Long.MIN_VALUE : rel.readyAt(InteractionChooser.shortestCooldown(coworkers));
    }
}
