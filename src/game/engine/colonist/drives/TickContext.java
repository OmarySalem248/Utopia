package game.engine.colonist.drives;

import game.engine.actions.colonistActions.genericMacroActions.FoodSearchAction;
import game.engine.colonist.ActionManager;
import game.engine.colonist.Colonist;
import game.engine.colonist.HungerLevel;
import game.engine.colonist.Tiredness;
import game.engine.inventory.items.ItemType;
import game.engine.time.GameTime;

/** How a Utopian is at the start of a waking tick, worked out once and shared by every {@link Drive}. */
public final class TickContext {

    public final ActionManager am;
    public final Colonist colonist;
    public final GameTime time;
    public final int tick;

    public final Tiredness tiredness;
    /** Tired enough to head home when off duty: the night threshold only counts from 22:00 to 06:00. */
    public final boolean tired;
    public final boolean exhausted;
    /** Their shift is on and their work isn't done (as of the start of this tick). */
    public final boolean onDuty;

    public final HungerLevel hunger;
    public final boolean hasFood;
    private boolean seekingFood;

    public TickContext(ActionManager am, GameTime time, boolean workDone) {
        this.am = am;
        this.colonist = am.getColonist();
        this.time = time;
        this.tick = time.tick();
        this.tiredness = colonist.getTiredness();
        this.tired = switch (tiredness) {
            case RESTED -> false;
            case NIGHT_TIRED -> time.hour() >= 22 || time.hour() < 6;
            case TIRED, EXHAUSTED, COLLAPSED -> true;
        };
        this.exhausted = tiredness == Tiredness.EXHAUSTED || tiredness == Tiredness.COLLAPSED;
        this.onDuty = am.status().getshouldWork() && !workDone;
        this.hunger = colonist.getHungerLevel();
        this.hasFood = colonist.getInventory().hasType(ItemType.FOOD);
        this.seekingFood = am.getQueue().isQueued(FoodSearchAction.class);
    }

    /** Looking for food, or about to as soon as work can be put down: no sleep, no new work, no leisure. */
    public boolean seekingFood() { return seekingFood; }
    void startSeekingFood() { seekingFood = true; }
}
