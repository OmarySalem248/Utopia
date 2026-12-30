package game.engine.colonist.drives;

import game.engine.actions.colonistActions.genericMacroActions.MacroAction;
import game.engine.actions.colonistActions.genericMicroActions.MoveAction;
import game.engine.actions.colonistActions.workAction.WorkAction;
import game.engine.actions.queue.QueuedAction;
import game.engine.colonist.ActionManager;
import game.engine.colonist.mood.Emotion;
import game.engine.colonist.mood.Mood;
import game.engine.colonist.mood.reactions.EmotionReaction;
import game.engine.colonist.mood.reactions.ReactionContext;
import game.engine.event.timeline.Category;
import game.engine.event.timeline.Importance;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;

/**
 * An emotion at {@link #EXTREME} or more for {@link #ENDURES} ticks gets the better of them: they do one of the
 * {@link EmotionReaction}s to it, whichever suits them, chosen with chance in proportion to how well it fits. While it
 * runs, no work, leisure or starting conversations. It comes after hunger and sleep: those bump it, and it resumes.
 * TODO author: every number here is a placeholder.
 */
public final class ExtremeEmotionDrive implements Drive {

    public static final int EXTREME = 80;
    /** How long it has to last. */
    public static final int ENDURES = 180;
    /** From one reaction starting to the next, at the earliest. */
    public static final int COOLDOWN = 1440;
    /** When nothing suited them: how long before considering it again. */
    private static final int RETRY = 60;

    private final LeisureDrive leisure;
    private final List<EmotionReaction> reactions;
    private final Map<Emotion, Integer> extremeSince = new EnumMap<>(Emotion.class);
    private int nextAt = Integer.MIN_VALUE;
    private MacroAction current;

    public ExtremeEmotionDrive(LeisureDrive leisure, List<EmotionReaction> reactions) {
        this.leisure = leisure;
        this.reactions = reactions;
    }

    /** In the middle of a reaction, even if food or sleep has interrupted it. */
    public boolean isReacting() { return current != null && !current.getComplete(); }

    @Override
    public boolean consider(TickContext ctx) {
        if (isReacting()) {
            resume(ctx);
            return true;
        }
        Emotion overwhelming = overwhelming(ctx.colonist.getMood(), ctx.tick);
        if (overwhelming == null || ctx.tick < nextAt || ctx.seekingFood()) return false;
        return react(ctx, overwhelming);
    }

    /** The strongest emotion that has been extreme for long enough, or null. */
    private Emotion overwhelming(Mood mood, int tick) {
        Emotion strongest = null;
        for (Emotion e : Emotion.values()) {
            if (mood.level(e) < EXTREME) {
                extremeSince.remove(e);
                continue;
            }
            int since = extremeSince.computeIfAbsent(e, k -> tick);
            if (tick - since >= ENDURES && (strongest == null || mood.level(e) > mood.level(strongest))) strongest = e;
        }
        return strongest;
    }

    private boolean react(TickContext ctx, Emotion emotion) {
        ActionManager am = ctx.am;
        ReactionContext context = new ReactionContext(am, emotion, ctx.colonist.getMood().mainCause(emotion), ctx.tick);
        EmotionReaction reaction = pick(reactions, context, ThreadLocalRandom.current());
        if (reaction == null) {
            nextAt = ctx.tick + RETRY;
            return false;
        }
        // Not while something can't be dropped (goods in hand): try again next tick
        WorkAction work = am.getQueue().getWork();
        if (work != null && !work.canStopNow()) return false;
        if (leisure.isActive() && !leisure.end()) return false;
        if (work != null) {
            work.setReminder(ctx.colonist.getAssignedBuilding());
            work.setComplete(true);
        }
        nextAt = ctx.tick + COOLDOWN;
        current = reaction.start(context);
        am.record(Importance.NOTABLE, Category.HEALTH, ctx.colonist, reaction.describe());
        resume(ctx);
        return true;
    }

    /** (Re)queue the reaction, unless it's there already or something more pressing is on. */
    private void resume(TickContext ctx) {
        var queue = ctx.am.getQueue();
        if (queue.contains(current) || ctx.seekingFood() || queue.isQueued(MoveAction.class)) return;
        queue.add(new QueuedAction(current, Priority.REACTION, false, true));
    }

    /** One of the reactions to this emotion, with chance in proportion to fit; null if none fits. */
    public static EmotionReaction pick(List<EmotionReaction> reactions, ReactionContext ctx, RandomGenerator rng) {
        int total = 0;
        int[] fits = new int[reactions.size()];
        for (int i = 0; i < fits.length; i++) {
            EmotionReaction r = reactions.get(i);
            fits[i] = r.emotion() == ctx.emotion() ? Math.max(0, r.fit(ctx)) : 0;
            total += fits[i];
        }
        if (total == 0) return null;
        int roll = rng.nextInt(total);
        for (int i = 0; i < fits.length; i++) {
            roll -= fits[i];
            if (roll < 0) return reactions.get(i);
        }
        return null; // unreachable
    }
}
