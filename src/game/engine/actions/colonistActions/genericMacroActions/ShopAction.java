package game.engine.actions.colonistActions.genericMacroActions;

import game.engine.actions.colonistActions.genericMicroActions.MoveAction;
import game.engine.actions.interactions.BuyInteraction;
import game.engine.actions.queue.QueuedAction;
import game.engine.buildings.Building;
import game.engine.buildings.BuildingType;
import game.engine.buildings.Dwelling;
import game.engine.buildings.workplaces.InternalMarket;
import game.engine.colonist.ActionManager;
import game.engine.colonist.ColonistAvatar;
import game.engine.colonist.desires.Desire;
import game.engine.colonist.desires.DesireAction;
import game.engine.colonist.topics.experience.HomeExperience;
import game.engine.colonist.personality.PersonalityTraits;
import game.engine.event.timeline.Category;
import game.engine.inventory.Delivery;
import game.engine.inventory.items.Item;
import game.engine.map.tiles.BuildingSnapshot;
import game.engine.map.tiles.Tile;

import java.util.EnumSet;
import game.engine.colonist.topics.experience.WorldExperience;

/**
 * Going after a desire for an item, bought at an Internal Market:
 * 1. walk to the nearest remembered market;
 * 2. find an on-duty trader there and buy one (a {@link BuyInteraction}), patience allowing;
 * 3. carry it home and put it in the house.
 * If it falls through (nobody serving, sold out, can't afford it) the desire goes on cooldown.
 */
public class ShopAction extends MacroAction implements DesireAction {

    /** A failed trip leaves the desire alone this long (as long as a failed search). */
    public static final int FAILED_COOLDOWN = 360;
    /** How long a customer of average (0) patience waits for a trader; patience -100..100 makes it 0.5x..1.5x. */
    private static final int BASE_WAIT = 60;

    @Override
    public Category timelineCategory() { return Category.OTHER; }

    private enum Stage { TO_MARKET, FIND_TRADER, BUYING, CARRYING_HOME }

    private final Desire desire;
    private final Class<? extends Item> itemClass;
    private Stage stage = Stage.TO_MARKET;
    private InternalMarket market;
    private BuyInteraction buying;
    private DeliverAction carrying;
    private Delivery goods;
    private int waited = 0;
    private String outcome = null;

    public ShopAction(ActionManager colonist, Desire desire, Class<? extends Item> itemClass) {
        super("Going shopping", colonist);
        this.desire = desire;
        this.itemClass = itemClass;
    }

    @Override
    public String timelineText() { return outcome; }

    @Override
    public void updateQueue() {
        switch (stage) {
            case TO_MARKET -> {
                if (getMicroQueue().isQueued(MoveAction.class)) return;
                BuildingSnapshot snap = colonistam.getMemoryMap().nearestBuilding(
                        EnumSet.of(BuildingType.MARKET), colonistam.getCurrentTile().getCoords());
                if (snap == null) { fail(null); return; }
                if (!colonistam.getCurrentTile().same(snap.coords())) {
                    setName("Going shopping for a " + itemClass.getSimpleName());
                    queueAction(new QueuedAction(new MoveAction(colonistam, snap.coords()), 30, false, true));
                    return;
                }
                Building here = colonistam.getCurrentTile().getBuilding();
                if (!(here instanceof InternalMarket m)) { fail(null); return; } // it's gone
                market = m;
                stage = Stage.FIND_TRADER;
            }
            case FIND_TRADER -> {
                if (!market.hasForSale(itemClass)) { fail("found no " + itemClass.getSimpleName() + " for sale"); return; }
                if (waited++ > patience()) { fail("left the market without being served"); return; }
                ColonistAvatar trader = findTrader();
                if (trader == null) {
                    setName("Waiting for a trader");
                    return;
                }
                BuyInteraction talk = new BuyInteraction(colonist, trader.getColonist(), market, itemClass,
                        colonistam.getEventBus());
                if (!talk.claim(now())) return;
                setName("Buying a " + itemClass.getSimpleName());
                buying = talk;
                queueAction(new QueuedAction(talk, 30, true, false));
                stage = Stage.BUYING;
            }
            case BUYING -> {
                if (!buying.getComplete()) return;
                Item item = buying.getBought();
                if (item == null) { fail("couldn't buy a " + itemClass.getSimpleName()); return; }
                colonistam.experience(new WorldExperience.Bought(item));
                Dwelling home = colonist.getDwelling();
                goods = new Delivery();
                goods.addItems(item, 1);
                carries(goods);
                if (home == null || home.getRealCoords() == null) { // nowhere to put it: keep it on them
                    colonist.getInventory().add(item, 1);
                    goods.getItems().clear();
                    done();
                    return;
                }
                setName("Taking a " + item.getName() + " home");
                carrying = new DeliverAction(colonistam, goods, home.getRealCoords(), home.getInv());
                queueAction(new QueuedAction(carrying, 30, true, false));
                stage = Stage.CARRYING_HOME;
            }
            case CARRYING_HOME -> {
                if (!carrying.getComplete()) return;
                // shortcut: a full home leaves the item in hand (lost when the action ends); homes hold 400, furniture weighs 8-15
                colonistam.experience(new HomeExperience.ContentsChanged());
                done();
            }
        }
    }

    private void done() {
        colonistam.getMemory().getDesires().remove(desire.key());
        outcome = "bought " + desire.describe();
        setComplete(true);
    }

    private void fail(String why) {
        desire.failedAt(now(), FAILED_COOLDOWN);
        outcome = why;
        setComplete(true);
    }

    /** Trading staff on duty at this market on the tiles around us. */
    private ColonistAvatar findTrader() {
        for (Tile tile : colonistam.getNearbyTiles()) {
            if (tile == null || tile.getBuilding() != market) continue;
            for (ColonistAvatar other : tile.getColonists()) {
                if (other.getColonist() == colonist) continue;
                if (market.isOnDuty(other.getColonist(), now())) return other;
            }
        }
        return null;
    }

    private int patience() {
        return BASE_WAIT * (200 + colonist.getPersonality().getTrait(PersonalityTraits.PATIENCE)) / 200;
    }

    private int now() {
        return colonistam.getTime() != null ? colonistam.getTime().tick() : 0;
    }

    /** Not once they've paid and are carrying it home. */
    @Override
    public boolean canStopNow() {
        return stage != Stage.BUYING && stage != Stage.CARRYING_HOME;
    }
}
