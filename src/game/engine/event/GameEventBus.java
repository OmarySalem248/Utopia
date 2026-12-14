package game.engine.event;

import game.engine.event.domain.EconomyEvent;
import game.engine.event.domain.EngineeringEvent;
import game.engine.event.domain.EnvironmentEvent;
import game.engine.event.domain.MapEvent;
import game.engine.event.domain.MineEvent;
import game.engine.event.domain.MovementEvent;
import game.engine.event.domain.PopulationEvent;
import game.engine.event.domain.TimeEvent;
import game.engine.event.domain.TimelineEvent;

/**
 * The game's global events, split into one small {@link EventBus} per area of the game. Fire on the
 * bus for the event's area, e.g. {@code bus.mine().fire(hit)}; the generic bound makes firing an event
 * on the wrong bus a compile error. The handlers that change the real world are in
 * {@code engine.event.handlers}, one class per bus.
 *
 * <p>To add an area (government, relationships...): add a marker interface in
 * {@code engine.event.domain}, a field and accessor here, and a handler class registered by
 * {@link EventManager}. Events about one colonist or one building go on that object's own bus instead
 * ({@code ActionManager.events()}, {@code Building.events()}).
 */
public class GameEventBus {
    private final EventBus<MovementEvent> movement = new EventBus<>();
    private final EventBus<MapEvent> map = new EventBus<>();
    private final EventBus<EnvironmentEvent> environment = new EventBus<>();
    private final EventBus<MineEvent> mine = new EventBus<>();
    private final EventBus<EngineeringEvent> engineering = new EventBus<>();
    private final EventBus<EconomyEvent> economy = new EventBus<>();
    private final EventBus<TimeEvent> time = new EventBus<>();
    private final EventBus<PopulationEvent> population = new EventBus<>();
    private final EventBus<TimelineEvent> timeline = new EventBus<>();

    /** Colonists stepping between tiles. */
    public EventBus<MovementEvent> movement() { return movement; }
    /** Vision rays, 3x3 observation and neighbour lookups on the real map. */
    public EventBus<MapEvent> map() { return map; }
    /** Trees and other map objects: damage, felling, regrowth. */
    public EventBus<EnvironmentEvent> environment() { return environment; }
    /** The underground mine: hits and looking around. */
    public EventBus<MineEvent> mine() { return mine; }
    /** Workshop orders needing an engineer, finished building projects. */
    public EventBus<EngineeringEvent> engineering() { return engineering; }
    /** Sales, restaurant orders, goods produced. */
    public EventBus<EconomyEvent> economy() { return economy; }
    /** Requests to schedule a Tickable on the clock. */
    public EventBus<TimeEvent> time() { return time; }
    /** New Utopians joining the colony. */
    public EventBus<PopulationEvent> population() { return population; }
    /** Colonist timeline entries. */
    public EventBus<TimelineEvent> timeline() { return timeline; }
}
