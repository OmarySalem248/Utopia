package game.engine;


import game.engine.buildings.workplaces.EngineeringHub;
import game.engine.actions.colonyActions.ColonyAction;
import game.engine.buildings.*;
import game.engine.buildings.projects.BuildingProject;
import game.engine.colonist.personality.PersonalityFactory;
import game.engine.colonist.Pregnancy;
import game.engine.economy.Treasury;
import game.engine.engineering.ColonyEngineeringEventQueue;
import game.engine.government.ColonyLeadership;
import game.engine.inventory.ColonyInvMap;
import game.engine.inventory.Inventory;
import game.engine.inventory.Resources;
import game.engine.map.GameMap;
import game.engine.map.tiles.Tile;
import game.engine.relationships.Relationship;
import game.engine.colonist.career.profession.ProfessionRegistry;

import game.engine.actions.colonyActions.AssignAction;

import game.engine.colonist.Colonist;


import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;


public class Colony {
    private List<Colonist> colonists;
    List<BuildingProject> projects;

    private List<Building> buildings;

    private PersonalityFactory persfact;
    private int netfoodprod;

    private int fooddemand;

    private ColonyLeadership leadership;


    private String status;

    private ColonyInvMap invMap = new ColonyInvMap();
    private GameMap map;
    private Resources resources;
    private static final AtomicInteger ID_GENERATOR = new AtomicInteger(1);
    private int id;

    private Inventory inv;

    private final Treasury treasury = new Treasury();
    private final ColonyEngineeringEventQueue engineeringQueue = new ColonyEngineeringEventQueue();

    public Colony( Resources startingResources, GameMap map) {
        this.id = ID_GENERATOR.incrementAndGet();
        this.map = map;
        this.resources = startingResources;
        this.colonists = new ArrayList<>();
        this.buildings = new ArrayList<>();


        this.persfact = new PersonalityFactory();
        Colonist Jeff =new Colonist(this,"Jeff", ProfessionRegistry.get("Farmer"),35,1000,1,'M',persfact.futureDictator());

        colonists.add(Jeff);



        Colonist Troy =  new Colonist(this,"Troy",ProfessionRegistry.get("Farmer"), 19,1000,1,'M',persfact.funGuy());
        colonists.add(Troy);

        // Engineers, for the engineering hub: building, smelting and crafting
        colonists.add(new Colonist(this,"Abed",ProfessionRegistry.get("Engineer"),20,1000,1,'M',persfact.awkwardDude()));
        colonists.add(new Colonist(this,"Annie",ProfessionRegistry.get("Engineer"),19,1000,1,'F',persfact.perfectionist()));

        // Woodcutter, for the lumber mill
        colonists.add(new Colonist(this,"Britta",ProfessionRegistry.get("WoodCutter"),28,1000,1,'F',persfact.comedian()));

        // Miner, for the mine
        colonists.add(new Colonist(this,"Shirley",ProfessionRegistry.get("Miner"),43,1000,1,'F',persfact.caring()));

        // Trader, for the exomarket
        colonists.add(new Colonist(this,"Pierce",ProfessionRegistry.get("Trader"),75,1000,1,'M',persfact.turd()));


        fooddemand = colonists.size();
        this.initializeRelationships();

        this.leadership = new ColonyLeadership(this);
        this.status ="The crew are lost!";
        ArrayList<BuildingProject> projects= new ArrayList<BuildingProject>();
        for(Building building : map.getBuildings()){
            if(!building.isClaimed()) {
                this.addBuilding(building);
            }
        }

        for (Colonist c : colonists) {
            for(Building b :buildings) {
                if (b instanceof EmployingBuilding e && e.canAssign(c) && e.hasVacancy()) {
                    AssignAction assign = new AssignAction(c,e);
                    assign.execute(this);

                }
            }

        }
    }


    public void addColonist(Colonist colonist){
        colonists.add(colonist);
    }

    public List<Colonist> getColonists() {
        return colonists;
    }

    /** Where workshops' requests for engineers arrive; each goes to the nearest Engineering Hub. */
    public ColonyEngineeringEventQueue getEngineeringQueue() {
        return engineeringQueue;
    }

    /** The player's credits, the industry budgets and the wage table. */
    public Treasury getTreasury() {
        return treasury;
    }

    public ColonyInvMap getInvMap(){
        return invMap;
    }


    public Resources getResources() {
        return resources;
    }

    public String getStatus(){
        return status;
    }
    public void setStatus(String status){
        this.status = status;
    }
    public int getPopulation() {
        return colonists.size();
    }

    public void initializeRelationships() {
        for (Colonist c1 : colonists) {
            for (Colonist c2 : colonists) {
                if (c1 != c2) {
                    if (!c1.getRelationships().hasRelationshipWith(c2)) {
                        c1.getRelationships().addRelationship(
                                new Relationship(c1,c2, "None")
                        );
                    }
                }
            }
        }
    }
    public Colonist findColonistById(int id) {
        return colonists.stream()
                .filter(c -> c.getId() == id)
                .findFirst()
                .orElse(null);
    }
    public Building findBuildingById(int id) {
        return buildings.stream()
                .filter(c -> c.getId() == id)
                .findFirst()
                .orElse(null);
    }



    public ColonyLeadership getLeadership(){return  leadership;}





    public int getNetfoodprod(){return netfoodprod;}
    public void ageColonists() {
        List<Pregnancy> newBirths = new ArrayList<>();

        for (Colonist c : colonists) {
            c.age();


            if (c.getPregnancy() != null) {
                Pregnancy due = c.getPregnancy().progress();
                if(due != null){
                    newBirths.add(due);
                }
            }
        }


        for(Pregnancy due: newBirths){
            due.birth();
        }
    }



    private void removeDeadColonists() {
        if(getLeadership().getCurrentLeader()!= null){
            if(!getLeadership().getCurrentLeader().isAlive()) {
                getLeadership().changeLeader();
            }
        }
        colonists.removeIf(c -> !c.isAlive());


    }







    public void addBuilding(Building building){
        if(building.getBType() == BuildingType.STORAGE){
            invMap.register(building);
        }
        building.claim(id);
        this.buildings.add(building);
        if (building instanceof EngineeringHub hub) engineeringQueue.hubAdded(hub);

    }

    public boolean performAction(ColonyAction action) {
        return action.execute(this);
    }

    public boolean feedColonist(Colonist c, int extraFood) {
        if (resources.getFood() >= extraFood) {
            c.feedExtra(extraFood);
            return true;
        }
        return false;
    }

    public List<Building> getBuildings() {
        return buildings;
    }

    public int getFoodDemand() {
        fooddemand = 0;
        for(Colonist c:colonists){
            fooddemand += c.getFoodConsumption();
        }
        return fooddemand;
    }

    public boolean addProject(BuildingProject project, EngineeringHub activeHub) {
        Tile target = project.getTargetTile();
        if (target.hasBuilding() || target.hasEnviro() || target.getBuildProject() != null) return false;
        if (invMap.canAfford(project.getReqRes())){
            activeHub.addProject(project);
            target.setBuildProject(project);
            return true;

        }
        return false;
    }

    /** Put a finished project's building on the map and into the colony. */
    public synchronized void completeProject(BuildingProject project, GameMap map) {
        Tile target = project.getTargetTile();
        if (target.hasBuilding()) return; // already placed
        Building building = project.getResultingBuilding();
        map.placeBuilding(building, target.col, target.row);
        addBuilding(building);
        target.setBuildProject(null);
        project.getPartition().getStacks().clear(); // materials are used up
    }
}
