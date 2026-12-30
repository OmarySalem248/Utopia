package game.engine.colonist.memory;

import game.engine.colonist.desires.BucketedDesireSet;
import game.engine.colonist.desires.DesireSet;
import game.engine.colonist.memory.search.SearchRecord;
import game.engine.colonist.memory.search.SearchResult;
import game.engine.colonist.mind.Mind;
import game.engine.colonist.mood.Mood;
import game.engine.colonist.topics.TopicMemory;
import game.engine.relationships.RelationshipSet;
import game.engine.environment.EnviroType;
import game.engine.event.GameEventBus;
import game.engine.inventory.items.Item;
import game.engine.inventory.items.ItemType;
import game.engine.map.MemoryMap;
import game.engine.map.tiles.Coords;
import game.engine.map.tiles.MemoryTile;
import game.engine.map.tiles.Tile;
import game.engine.map.GameMap;
import game.engine.time.GameTime;

import java.util.*;

public class ColonistMemory {



    public ColonistMemory(MemoryMap memoryMap, GameEventBus eventbus, TopicMemory topics, RelationshipSet people, Mood mood){

        this.memoryMap = memoryMap;
        this.eventBus = eventbus;
        this.topics = topics;
        this.mind = new Mind(memoryMap, topics, people, desires, mood);
    }

    /** Everything this Utopian knows, by the shared {@link game.engine.colonist.mind.Ref} key. */
    private final Mind mind;

    public Mind getMind() { return mind; }

    /** Generic topics: what this Utopian has on their mind to talk about (docs/TOPICS_SYSTEM.md). */
    private final TopicMemory topics;

    public TopicMemory getTopics() { return topics; }

    private  GameEventBus eventBus;
    private MemoryMap memoryMap;
    private final Map<Class<? extends Item>, SearchRecord> classSearchHistory = new HashMap<>();
    private final Map<ItemType, SearchRecord>              typeSearchHistory  = new HashMap<>();

    public static final long SEARCH_COOLDOWN_TICKS = 360; // 6 hours

    /** Indefinite mental notes: wants beyond survival, kept until fulfilled (see the desires package). */
    private final DesireSet desires = new BucketedDesireSet();

    public DesireSet getDesires() { return desires; }

    private GameTime mentalTime = new GameTime(0,0,0,0,0);
    private HashMap<TodoType, ArrayList<ToDo>> todoMap = new HashMap<>();
    public void updateTime(GameTime time){
        mentalTime = time;
    }

    /** Called when a colonist sees a tile — updates or adds memory entry. */




    public void  addToDo(ToDo todo){

        TodoType type = todo.getType();
        if(todoMap.containsKey(type)){

            todoMap.get(type).add(todo);
        }
        else {

            ArrayList<ToDo> newArray = new ArrayList<>();
            newArray.add(todo);
            todoMap.put(type, newArray);
        }
    }

    public ToDo anyWorkToDo(){
        if(!todoMap.containsKey(TodoType.WORK)){
            return null;
        }
        else{
            ArrayList<ToDo> todoList = todoMap.get(TodoType.WORK);
            for(ToDo todo: todoList){
                if(todo.getTime().lessThan(mentalTime)){
                    todoList.remove(todo);
                    return todo;

                }
            }
        }
        return null;
    }
    public MemoryTile wanderUnexplored(MemoryTile current) {
        Random rand = new Random();
        List<Tile> neighbours = current.getNeighbours(eventBus);
        List<Tile> unexplored = neighbours.stream()
                .filter(n -> !hasSeen(n)).toList();
        List<Tile> candidates = unexplored.isEmpty() ? neighbours : unexplored;
        if (candidates.isEmpty()) return current;
        return (MemoryTile) candidates.get(rand.nextInt(candidates.size()));
    }

    public GameTime setTime(GameTime time, int minutes){
        return new GameTime(time.minute() + minutes% 60, time.hour() +Math.floorDiv(minutes,60),
                time.day() +Math.floorDiv(minutes,1440),(time.day() +Math.floorDiv(minutes,1440)%7),
                time.tick() + minutes);
    }
    public void recordClassSearch(Class<? extends Item> itemClass, SearchResult result, long currentTick, Tile foundAt) {
        long cooldown = result == SearchResult.FAILED ? currentTick + SEARCH_COOLDOWN_TICKS : 0;
        classSearchHistory.put(itemClass, new SearchRecord(result, cooldown, foundAt));
    }

    public SearchRecord getClassSearchRecord(Class<? extends Item> itemClass) {
        return classSearchHistory.get(itemClass);
    }

    public boolean isClassOnCooldown(Class<? extends Item> itemClass, long currentTick) {
        SearchRecord rec = classSearchHistory.get(itemClass);
        return rec != null && rec.isOnCooldown(currentTick);
    }

    public Tile recallClassLocation(Class<? extends Item> itemClass) {
        SearchRecord rec = classSearchHistory.get(itemClass);
        return (rec != null && rec.hasLocation()) ? rec.foundAt() : null;
    }

// ---- Type-based search history ----

    public void recordTypeSearch(ItemType type, SearchResult result, long currentTick, Tile foundAt) {
        long cooldown = result == SearchResult.FAILED ? currentTick + SEARCH_COOLDOWN_TICKS : 0;
        typeSearchHistory.put(type, new SearchRecord(result, cooldown, foundAt));
    }

    public SearchRecord getTypeSearchRecord(ItemType type) {
        return typeSearchHistory.get(type);
    }

    public boolean isTypeOnCooldown(ItemType type, long currentTick) {
        SearchRecord rec = typeSearchHistory.get(type);
        return rec != null && rec.isOnCooldown(currentTick);
    }

    public Tile recallTypeLocation(ItemType type) {
        SearchRecord rec = typeSearchHistory.get(type);
        return (rec != null && rec.hasLocation()) ? rec.foundAt() : null;
    }



// ---- Environmental object search history (trees, ...) ----

    private final Map<EnviroType, SearchRecord> enviroSearchHistory = new HashMap<>();

    public void recordEnviroSearch(EnviroType type, SearchResult result, long currentTick, Tile foundAt) {
        long cooldown = result == SearchResult.FAILED ? currentTick + SEARCH_COOLDOWN_TICKS : 0;
        enviroSearchHistory.put(type, new SearchRecord(result, cooldown, foundAt));
    }

    public SearchRecord getEnviroSearchRecord(EnviroType type) {
        return enviroSearchHistory.get(type);
    }

    public boolean isEnviroOnCooldown(EnviroType type, long currentTick) {
        SearchRecord rec = enviroSearchHistory.get(type);
        return rec != null && rec.isOnCooldown(currentTick);
    }

// ---- Recreation search history (is there a park/cafe I know of?) ----

    private SearchRecord recreationSearch;

    public void recordRecreationSearch(SearchResult result, long currentTick, Tile foundAt) {
        long cooldown = result == SearchResult.FAILED ? currentTick + SEARCH_COOLDOWN_TICKS : 0;
        recreationSearch = new SearchRecord(result, cooldown, foundAt);
    }

    public boolean isRecreationOnCooldown(long currentTick) {
        return recreationSearch != null && recreationSearch.isOnCooldown(currentTick);
    }

// ---- The mine (cave tiles mined out or seen, previous mining path) ----

    private final MineMemory mineMemory = new MineMemory();

    public MineMemory getMineMemory() { return mineMemory; }

    /** Returns all tiles the colonist has seen — useful for biased wandering. */

    public boolean hasSeen(Tile tile) {
        return !memoryMap.isFog(tile.col,tile.row);
    }

    public MemoryMap getMemoryMap() {
        return memoryMap;
    }

    public void observe(Coords coords) {
        MemoryTile current = (MemoryTile) memoryMap.getTileFromCoords(coords);
        FOVCalculator.calculate(current, 12,  eventBus, memoryMap);
        memoryMap.noteEdges(coords);

    }
}