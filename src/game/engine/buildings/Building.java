package game.engine.buildings;
import game.engine.buildings.events.BuildingEvent;
import game.engine.buildings.events.InventoryChanged;
import game.engine.event.EventBus;
import game.engine.colonist.Colonist;

import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import game.engine.inventory.Inventory;
import game.engine.inventory.items.Item;
import game.engine.map.tiles.Coords;
import game.engine.map.tiles.Tile;
import game.windows.buildingPanels.BuildingStatPanel;
import game.windows.buildingPanels.DefaultBuildingStatPanel;

import javax.imageio.ImageIO;

public abstract class Building {
    private Inventory inv;
    protected String name;
    private BuildingStatPanel panel;
    private int id;
    private Building prefStor;
    private Image image;

    private BuildingType type;
    private final EventBus<BuildingEvent> events = new EventBus<>();


    private ArrayList<Tile> tileCoords;

    private Coords coords;
    private static final AtomicInteger ID_GENERATOR = new AtomicInteger(0);

    private Inventory neededResources;

    private int colony = 0000;


    /**
     * This building's own event bus: workers, orders, inventory changes. Synchronous, on the firing
     * thread; see {@link BuildingEvent}.
     */
    public EventBus<BuildingEvent> events() { return events; }

    public Building(String name, int storage, BuildingType type) {
        this.name = name;
        this.type = type;
        this.inv = new Inventory(storage);
        inv.setOnChange(() -> events.fire(new InventoryChanged()));
        this.id = ID_GENERATOR.incrementAndGet();
        File f = new File("Resources/Graphics/" + getClass().getSimpleName() + ".jpg");
        if (f.exists()) {
            try {
                image = ImageIO.read(f);
            } catch (IOException e) {
                image = null;
            }
        }
        this.tileCoords = new ArrayList<>();
        // Unbounded while the recipe is filled in, then capped to exactly the recipe's weight
        this.neededResources = new Inventory(Float.MAX_VALUE);
        setNeededRes();
        getNeededResources().setMaxWeight((int) getNeededResources().getCurrentWeight());
        this.panel = null;

    }

    public void claim(int colony){
        this.colony = colony;
    }

    public boolean isClaimed(){
        return colony != 0000;
    }

    public abstract void setNeededRes();

    public Inventory getNeededResources(){
        return neededResources;
    }
    public void addNeededRes(Item item, int quantity){
        neededResources.add(item,quantity);
    }
    public void setTileCoords(Tile tile){
        this.tileCoords.add(tile);
    }
    public ArrayList<Tile> getCoords() { return tileCoords; }

    public Coords getRealCoords(){
        return coords;
    }
    public String getName() {
        return name;
    }

    public BuildingType getBType(){
        return type;
    }

    /** Which build-menu category this building is listed under, from its type. */
    public BuildCategory getCategory() {
        return switch (type) {
            case WORKPLACE, GOVERNMENT, MARKET -> BuildCategory.WORKPLACES;
            case RESTRAUNT, SOCIAL     -> BuildCategory.RECREATION;
            case DWELLING              -> BuildCategory.DWELLINGS;
            case STORAGE, LAB          -> BuildCategory.MISC;
        };
    }



    public Inventory getInv(){
        return inv;
    }



    @Override
    public String toString() {
        return getName();
    }


    public Image getImage() {
        return image;
    }

    public int getId() { return  id;
    }

    public void setCoords(Coords coords){
        this.coords = coords;
    }


    public String getType() {
        return name;
    }

    public void setPrefStor(Building stor){
        this.prefStor = stor;
    }

    public Building getPreferredStorage() {

        return prefStor;
    }

    public float getNeededResourcesWeight() {
        return neededResources.getMaxWeight();
    }

    public void setcoords(Tile tile) {
        this.tileCoords.add(tile);
    }

    public BuildingStatPanel getPanel() {
        if(panel == null){
            panel = buildPanel();
        }
        return panel;
    }

    public BuildingStatPanel buildPanel() {
        return new DefaultBuildingStatPanel(this);
    }


}