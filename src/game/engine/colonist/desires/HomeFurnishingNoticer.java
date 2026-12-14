package game.engine.colonist.desires;

import game.engine.colonist.topics.experience.Experience;
import game.engine.colonist.topics.experience.HomeExperience;
import game.engine.event.EventBus;
import game.engine.buildings.Building;
import game.engine.buildings.Dwelling;
import game.engine.colonist.ActionManager;
import game.engine.event.timeline.Category;
import game.engine.event.timeline.Importance;
import game.engine.inventory.Inventory;
import game.engine.map.tiles.BuildingSnapshot;
import game.engine.time.GameTime;

/**
 * At home, a Utopian looks around (refreshing their memory of what's in it) and notes any furniture
 * the home is short of: one table per house, one chair per resident.
 */
public class HomeFurnishingNoticer implements Noticer {

    @Override
    public void subscribe(ActionManager am, EventBus<Experience> events) {
        events.subscribe(HomeExperience.ArrivedHome.class, e -> notice(am));
        events.subscribe(HomeExperience.ContentsChanged.class, e -> notice(am));
    }

    private void notice(ActionManager am) {
        DesireSet desires = am.getMemory().getDesires();
        GameTime time = am.getTime();
        Dwelling home = am.getColonist().getDwelling();
        Building here = am.getCurrentTile().getBuilding();
        if (home == null || here != home) return;
        BuildingSnapshot snap = FurnishHomeDesire.homeSnapshot(am);
        if (snap == null) return;
        snap.updateInventory(here.getInv(), time.tick()); // they're standing in it: they see what's there
        Inventory seen = snap.getInventory();

        for (FurnishHomeDesire.Want want : FurnishHomeDesire.HOME_WANTS) {
            String key = FurnishHomeDesire.keyFor(want);
            boolean short_ = FurnishHomeDesire.count(seen, want.piece()) < want.wanted(home.getResidentCount());
            if (!short_) {
                desires.remove(key);
                continue;
            }
            FurnishHomeDesire desire = new FurnishHomeDesire(want, time.tick());
            if (desires.add(desire, am, time.tick())) {
                am.record(Importance.PERSONAL, Category.OTHER, am.getColonist(), "would like " + desire.describe());
            }
        }
    }
}
