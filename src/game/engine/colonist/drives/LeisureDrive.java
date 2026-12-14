package game.engine.colonist.drives;

import game.engine.actions.colonistActions.genericMacroActions.MacroAction;
import game.engine.actions.colonistActions.genericMacroActions.RecreationAction;
import game.engine.actions.colonistActions.workAction.WorkAction;
import game.engine.actions.queue.QueuedAction;
import game.engine.buildings.BuildingType;
import game.engine.colonist.ActionManager;
import game.engine.colonist.desires.Desire;
import game.engine.colonist.desires.DesireAction;
import game.engine.colonist.desires.DesireArbiter;
import game.engine.colonist.memory.search.SearchResult;
import game.engine.map.tiles.BuildingSnapshot;

/**
 * Off-duty time: going after a desire (see the desires package) or relaxing at the nearest remembered park or
 * cafe. One leisure at a time. {@link #windDown} puts it down when they're tired or work is due; {@link #consider}
 * starts the next.
 */
public final class LeisureDrive implements Drive {

    private final WorkDrive work;
    private final DesireArbiter desireArbiter = new DesireArbiter();
    /** What they're doing off duty: a RecreationAction or a desire's action. Null: nothing yet. */
    private MacroAction current = null;
    private final ActionManager am;

    public LeisureDrive(ActionManager am, WorkDrive work) {
        this.am = am;
        this.work = work;
    }

    /** Still at their leisure: not finished, and not bumped off the queue by something more pressing. */
    public boolean isActive() {
        return current != null && !current.getComplete() && am.getQueue().contains(current);
    }

    /** Put leisure down, if it can be right now (a desire mid-errand may not). @return true if it was ended */
    public boolean end() {
        if (!isActive()) return false;
        if (current instanceof DesireAction da && !da.canStopNow()) return false;
        current.setComplete(true);
        return true;
    }

    /** Leave leisure when tired (home to sleep) or when work is due. Never stops the tick. */
    public boolean windDown(TickContext ctx) {
        if ((ctx.tired || ctx.onDuty) && end() && ctx.tired) am.goHome();
        return false;
    }

    /** Off duty, not still wrapping up a shift and not after food: start some leisure, or go home if tired. */
    @Override
    public boolean consider(TickContext ctx) {
        // After an early leave the WorkAction stays queued, as it did when they walked home
        boolean wrappingUp = !work.isDone() && am.getQueue().isQueued(WorkAction.class);
        if (ctx.onDuty || wrappingUp || ctx.seekingFood() || isActive()) return false;
        if (ctx.tired) {
            if (!am.status().getatHome()) am.goHome();
        } else if (!pursueDesire(ctx)) {
            seekRecreation(ctx);
        }
        return false;
    }

    /**
     * Go after the most urgent desire nothing blocks, unless the arbiter prefers recreation (by default, while the
     * social battery is above its urgency). True if one was queued.
     */
    private boolean pursueDesire(TickContext ctx) {
        Desire desire = am.getMemory().getDesires().best(am, ctx.tick);
        if (desire == null || !desireArbiter.prefersDesire(desire, ctx.colonist, ctx.tick)) return false;
        start(desire.pursue(am));
        return true;
    }

    /** Head for the nearest remembered park or cafe; with none in memory, go home. */
    private void seekRecreation(TickContext ctx) {
        // Memory first, so a park or cafe spotted since a failed search is used straight away
        BuildingSnapshot venue = am.getMemoryMap().nearestBuilding(BuildingType.RECREATION, am.getCurrentTile().getCoords());
        if (venue == null) {
            if (!am.getMemory().isRecreationOnCooldown(ctx.tick)) {
                am.getMemory().recordRecreationSearch(SearchResult.FAILED, ctx.tick, null);
            }
            if (!am.status().getatHome()) am.goHome();
            return;
        }
        am.getMemory().recordRecreationSearch(SearchResult.SUCCESS, ctx.tick, am.getMemoryMap().getTile(venue.coords()));
        start(new RecreationAction(am, venue));
    }

    private void start(MacroAction action) {
        current = action;
        am.getQueue().add(new QueuedAction(action, Priority.LEISURE, false, true));
    }
}
