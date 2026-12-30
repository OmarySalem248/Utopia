package game.engine.colonist.drives;

import game.engine.inventory.items.Item;
import game.engine.colonist.FoodPreference;
import game.engine.actions.colonistActions.genericMacroActions.FoodSearchAction;
import game.engine.actions.colonistActions.genericMacroActions.OrderFoodAction;
import game.engine.actions.colonistActions.genericMicroActions.consumeActions.ConsumeAction;
import game.engine.actions.colonistActions.workAction.WorkAction;
import game.engine.actions.queue.ActionQueue;
import game.engine.actions.queue.QueuedAction;
import game.engine.buildings.Building;
import game.engine.buildings.Restaurant;
import game.engine.colonist.ActionManager;
import game.engine.colonist.Colonist;
import game.engine.colonist.HungerLevel;
import game.engine.colonist.effects.EffectsManager;
import game.engine.colonist.effects.ExtremeStarvationEffect;
import game.engine.colonist.effects.HungerEffect;
import game.engine.colonist.effects.StarvationEffect;
import game.engine.event.timeline.Category;
import game.engine.event.timeline.Importance;
import game.engine.inventory.items.ItemStack;
import game.engine.inventory.items.ItemType;
import game.engine.inventory.items.consumable.Consumable;
import game.engine.time.GameTime;

import java.util.List;

/**
 * Hunger: each level also does what the levels below it do. Peckish with food on them they
 * don't refuse ({@link FoodPreference}): eat it. Hungry, off duty
 * and in someone else's staffed restaurant: order. Famished with nothing on them: go looking, even mid-shift.
 */
public final class HungerDrive implements Drive {

    /** Ticks between orders at a restaurant. */
    private static final int ORDER_COOLDOWN = 60;

    private final LeisureDrive leisure;
    private long lastOrderTick = -ORDER_COOLDOWN;

    public HungerDrive(LeisureDrive leisure) {
        this.leisure = leisure;
    }

    @Override
    public boolean consider(TickContext ctx) {
        ActionManager am = ctx.am;
        Colonist colonist = ctx.colonist;
        ActionQueue queue = am.getQueue();

        if (ctx.hunger.compareTo(HungerLevel.PECKISH) >= 0 && ctx.hasFood && !queue.isQueued(ConsumeAction.class)) {
            Item food = bestCarried(colonist);
            if (food != null) {
                queue.add(new QueuedAction(new ConsumeAction(am, (Consumable) food), Priority.WORK, true, false));
                colonist.getInventory().remove(food, 1);
            }
        }

        Building here = am.getCurrentTile().getBuilding();
        // Off duty only: work would walk them out mid-order (famished workers leave work via the food search).
        // Not at their own workplace: staff eat staff meals on shift, and off shift there's usually nobody to serve them
        if (ctx.hunger.compareTo(HungerLevel.HUNGRY) >= 0 && !ctx.seekingFood() && !ctx.onDuty
                && here instanceof Restaurant restaurant && restaurant != colonist.getAssignedBuilding()
                && restaurant.isManned(ctx.tick) && !restaurant.refusesMenu(colonist)
                && !queue.isQueued(OrderFoodAction.class)
                && ctx.tick - lastOrderTick >= ORDER_COOLDOWN) {
            // Parallel and not interruptible: whatever brought them here (recreation) carries on
            queue.add(new QueuedAction(new OrderFoodAction(am, restaurant), Priority.WORK, true, false));
            lastOrderTick = ctx.tick;
        }

        // Famished with nothing on them: go looking, even mid-shift (once the work can be put down).
        // Not while a recent search came up empty; then the hunger effect applies instead.
        if (ctx.hunger == HungerLevel.FAMISHED && !ctx.hasFood && !ctx.seekingFood()
                && !am.getMemory().isTypeOnCooldown(ItemType.FOOD, ctx.tick)) {
            WorkAction work = queue.getWork();
            if (work == null || work.canStopNow()) {
                if (work != null) {
                    // Not workDone: once fed they head back (an empty workplace sends them off again via early leave)
                    work.setReminder(colonist.getAssignedBuilding());
                    work.setComplete(true);
                }
                leisure.end();
                queue.add(new QueuedAction(new FoodSearchAction(am), Priority.FOOD, false, true));
            }
            ctx.startSeekingFood(); // also while waiting to put work down: no sleeping, no new work
        }
        return false;
    }

    /** The food they carry that they fancy most, or null if they refuse all of it for now. */
    private static Item bestCarried(Colonist colonist) {
        Item best = null;
        for (ItemStack stack : colonist.getInventory().getByType(ItemType.FOOD)) {
            Item food = stack.getItem();
            if (FoodPreference.refuses(colonist, food)) continue;
            if (best == null || FoodPreference.score(colonist, food) > FoodPreference.score(colonist, best)) best = food;
        }
        return best;
    }

    /**
     * Every tick, awake or not. Famished and the last food search failed: the hunger effect for this tier (over 90
     * extreme starvation, over 75 starvation, else hunger). Gone once hunger is back to 50 or less.
     */
    public void updateEffect(ActionManager am, GameTime time) {
        Colonist colonist = am.getColonist();
        EffectsManager effects = colonist.getEffects();
        int hunger = colonist.getHunger();
        if (hunger <= 50) {
            effects.remove(HungerEffect.class); // fed again (removes the starvation tiers too)
            return;
        }
        // Still famished but searching again: keep whatever effect they have
        if (!am.getMemory().isTypeOnCooldown(ItemType.FOOD, time.tick())) return;
        HungerEffect tier = hunger > 90 ? new ExtremeStarvationEffect()
                          : hunger > 75 ? new StarvationEffect()
                          : new HungerEffect();
        if (effects.has(tier.getClass())) return;
        effects.remove(HungerEffect.class);
        effects.add(tier);
        if (tier instanceof ExtremeStarvationEffect) am.record(Importance.URGENT, Category.HEALTH, colonist, "is starving to death");
        else if (tier instanceof StarvationEffect) am.record(Importance.URGENT, Category.HEALTH, colonist, "has started to starve");
        else am.record(Importance.NOTABLE, Category.HEALTH, colonist, "is going hungry");
    }
}
