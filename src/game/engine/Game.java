package game.engine;

import game.engine.buildings.Building;
import game.engine.buildings.Dwelling;
import game.engine.buildings.dwelling.House;
import game.engine.buildings.misc.Utopilab;
import game.engine.colonist.ActionManager;
import game.engine.colonist.Colonist;
import game.engine.colonist.ColonistAvatar;
import game.engine.colonist.ColonistGen;
import game.engine.economy.Payroll;
import game.engine.event.EventManager;
import game.engine.event.GameEvent;
import game.engine.event.GameEventBus;
import game.engine.event.GameEventType;
import game.engine.event.events.UtopianReady;
import game.engine.event.timeline.Category;
import game.engine.event.timeline.Importance;
import game.engine.event.timeline.Timeline;
import game.engine.event.timeline.TimelineEntry;
import game.engine.inventory.Resources;
import game.engine.map.tiles.Tile;
import game.engine.map.GameMap;
import game.engine.time.GameClock;
import game.engine.modes.AssignMode;
import game.engine.modes.BuildMode;

public class Game {

    private final EventManager eman;
    private int turn;

    private GameMap map;
    private Colony colony;

    private final GameEventBus eventBus = new GameEventBus();

    private GameClock clock;
    private final Timeline timeline;

    private BuildMode buildMode = new BuildMode();
    private final AssignMode assignMode = new AssignMode();
    private String status;

    public Game() {
        this.turn = 1;

        this.map = GameMap.getBasicMap();
        this.colony = new Colony( new Resources(20, 15, 10),map);
        int x = 10;
        int y= 12;
        for(Colonist c: this.colony.getColonists()){

            House house = new House();
            house.addResident(c);
            Tile startingTile = map.getTile(x,y);
            ColonistAvatar avatar = new ColonistAvatar(c,map.getTile(x,y));
            avatar.setActionManager(new ActionManager(avatar, startingTile, eventBus));
            this.map.placeBuilding(house,x,y);
            map.addAvatar(avatar);
            x++;
            y++;
        }
        this.eman = new EventManager(this, eventBus);
        this.status = this.colony.getStatus();

        this.clock = new GameClock(this);
        clock.schedule(new Payroll(colony, eventBus), Payroll.INTERVAL); // wages, every hour on the hour
        this.timeline = new Timeline(eventBus, clock);

    }

    public int getTurn() {
        return turn;
    }

    public GameClock getClock() {
        return clock;
    }

    public GameMap getMap() {
        return map;
    }


    public String getStatus(){
        return this.colony.getStatus();
    }
    public GameEventBus getEventBus() {
        return eventBus;
    }

    public Timeline getTimeline() {
        return timeline;
    }


    public Colony getColony() {
        return colony;
    }

    public ActionManager addColonist(Colonist c, Tile starting){
        colony.addColonist(c);
        ColonistAvatar avatar = new ColonistAvatar(c, starting);
        ActionManager am = new ActionManager(avatar, starting, eventBus);
        avatar.setActionManager(am);
        map.addAvatar(avatar);
        return am;
    }

    /** A home with room for one more, or null. */
    public Dwelling findFreeHome() {
        for (Building b : map.getBuildings()) {
            if (b instanceof Dwelling d && d.hasRoom()) return d;
        }
        return null;
    }

    /**
     * Brings a utopian out of the Utopilab: they appear on the lab's tile and move into a free home if
     * there is one. False (nothing happens) if the lab requires a home and none is free.
     * Runs on the clock thread at the start of a tick, before any colonist ticks.
     */
    public boolean spawnUtopian(UtopianReady ready) {
        Utopilab lab = ready.lab();
        Dwelling home = findFreeHome();
        if (home == null && lab.isRequireHome()) return false;
        if (lab.getCoords().isEmpty()) return false;

        Colonist c = new ColonistGen(colony).fromDesign(ready.design());
        addColonist(c, lab.getCoords().getFirst()).getMind().setTaste(ready.design().getTaste());
        colony.initializeRelationships();
        if (home != null) home.addResident(c);
        colony.setStatus("The colony welcomes " + c.getName());
        eventBus.fire(new GameEvent<>(GameEventType.TIMELINE, new TimelineEntry(clock.now(),
                Importance.NOTABLE, Category.OTHER, c, "came out of the Utopilab")));
        return true;
    }


    public BuildMode getBuildMode() {
        return buildMode;
    }

    public AssignMode getAssignMode() {
        return assignMode;
    }
}
