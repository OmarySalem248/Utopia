# Event System

Events are how colonists change the real world and how parts of the game hear about each other. There are three kinds of bus:

- **Global domain buses** on `GameEventBus`, one for each area of the game. Their handlers change the real map, mine, colony and clock.
- **A colonist bus** on each `ActionManager`, carrying that Utopian's experiences. It is queued and drained during their own tick.
- **A building bus** on each `Building`, for things about that building. It is synchronous.

All three are built on `EventBus<E>` (`engine.event`). Subscribers name the event class they want and receive it already typed, with no casts:

```java
bus.mine().subscribe(MineDamageEvent.class, hit -> mineMap.damage(hit));
bus.mine().fire(new MineDamageEvent(target, damage));
```

## `EventBus` and `QueuedEventBus`

| Class | Fire | Delivery |
| --- | --- | --- |
| `EventBus<E>` | `fire(e)` | Synchronous, on the thread that fires. Dispatch is by the event's exact class; `subscribeAll(handler)` receives every event on that bus. |
| `QueuedEventBus<E>` | `fire(e)` from any thread | Held until the owner calls `drain()`, then delivered in the order fired, on the owner's thread. Events fired while draining wait for the next drain. |

Listener lists are copy-on-write, so subscribing and firing are both safe from any thread. A bus does not lock anything else: a handler that touches shared state must guard that state itself (see Threading).

## Global domain buses (`GameEventBus`)

Each bus accepts only events that implement its marker interface in `engine.event.domain`, so firing an event on the wrong bus does not compile. Each bus has one handler class in `engine.event.handlers`, and `EventManager` creates them all when the game starts.

| Bus | Marker | Events | Handled by |
| --- | --- | --- | --- |
| `movement()` | `MovementEvent` | `ColonistMoveEvent` | `MovementHandlers`: moves the avatar on the real map. `Timeline` also logs it as a Minute entry. |
| `map()` | `MapEvent` | `ColonistCastRayEvent`, `TileGetNeighboursEvent` | `MapHandlers`: casts vision rays, fills in neighbours. (Who is near a colonist is kept on their avatar as people move: `ColonistAvatar.inReach()`.) |
| `environment()` | `EnvironmentEvent` | `EnviroDamageEvent`, `TreeGrownEvent` | `EnvironmentHandlers`: damages trees; when a tree is felled, starts its `GrowingTree` (which fires `TreeGrownEvent` when grown) and swaps it back via `GameMap.regrowTree`. |
| `mine()` | `MineEvent` | `MineDamageEvent`, `MineObserveEvent` | `MineHandlers`: applies hits to the `MineMap`, shows miners what's around. |
| `engineering()` | `EngineeringEvent` | `EngineeringRequest`, `BuildingCompleteEvent` | `EngineeringHandlers`: queues workshop requests for the nearest hub, places finished buildings. |
| `economy()` | `EconomyEvent` | `SaleEvent`, `OrderPlacedEvent`, `ResourceProducedEvent` | `EconomyHandlers`: `Treasury.applySale`, `Restaurant.placeOrder`, colony resources. |
| `time()` | `TimeEvent` | `ScheduleRequest` | `TimeHandlers`: schedules a `Tickable` on the clock. |
| `population()` | `PopulationEvent` | `UtopianReady` | `PopulationHandlers`: `Game.spawnUtopian` brings a grown Utopian out of the Utopilab. |
| `timeline()` | `TimelineEvent` | `TimelineEntry` | `Timeline` records it. |

Some events carry a mutable `Result` (for example `EnviroDamageEvent` and `MineDamageEvent`) or a list (`TileGetNeighboursEvent`). The handler fills it in and the firing action reads it straight after `fire` returns. This works because global delivery is synchronous.

## Colonist bus (`ActionManager.events()`)

Each Utopian has their own `QueuedEventBus<Experience>`: its events are the `Experience` records in `engine.colonist.topics.experience` (one sealed interface per kind, see `TOPICS_SYSTEM.md`). Fire with `am.experience(record)`, or `colonist.experience(record)` where only the `Colonist` is at hand, from any thread. `ActionManager.run` drains it at the start of that Utopian's tick (asleep too), so every handler runs on their own thread.

Subscribers, hooked on once when the `ActionManager` is made:

| Subscriber | Listens to | Does |
| --- | --- | --- |
| `Mind.subscribe` | every experience (`subscribeAll`) | `OpinionShaper.react`: gives a topic, moves an opinion |
| `Mind.subscribe` | every experience, after the above | `MoodShaper.react`: leaves a moodlet (`MOOD_SYSTEM.md`) |
| `ActionManager` | every `SocialExperience` | puts off loneliness |
| `Mind.subscribe` | `WorldExperience.Saw` (from `MemoryMap`, a building remembered) | `DesireSet.onBuildingRemembered` |
| `Mind.subscribe` | `MoneyExperience.WalletChanged` (from `Wallet`, often on another colonist's thread) | `DesireSet.onWalletChanged`, which reads the balance when it runs |
| `HomeFurnishingNoticer` | `HomeExperience.ArrivedHome` (noticed in `ActionManager.run`), `HomeExperience.ContentsChanged` (`ShopAction`) | notes furniture the home is short of |

Noticers subscribe through `Noticer.subscribe(am, events)`. `NoticerRegistry.subscribeAll` hooks every registered noticer onto each Utopian's bus when their `ActionManager` is created.

## Building bus (`Building.events()`)

Each building has its own synchronous `EventBus<BuildingEvent>`, for anyone who cares about that one building. The global `economy()` and `engineering()` events still go out as before; the building bus is in addition to them.

| Event (`engine.buildings.events`) | Fired by |
| --- | --- |
| `WorkerAssigned(worker)` / `WorkerRemoved(worker)` | `EmployingBuilding.addColonist` / `removeColonist` |
| `ResidentMovedIn(resident)` / `ResidentMovedOut(resident)` | `Dwelling.addResident` / `removeResident` (also when someone moves to another home) |
| `OrderPlaced(order)` | `Restaurant.placeOrder`, once the order is taken |
| `OrderServed(order)` | `Order.deliver`, on the restaurant the order belongs to |
| `CraftOrderAdded(order)` | `Workshop.addOrder` |
| `CraftOrderProgress(order)` | `CraftAction`, after each unit is made; `order.isOpen()` is false once the order is complete |
| `InventoryChanged` | the building's `Inventory`, after an `add`, `remove` or `take` that changed something |

Nothing in the game subscribes to building buses yet. The building panels already refresh every tick.

## Threading

Colonist groups tick in parallel (`ConflictGraph`), so events can be fired from several threads at once.

- **Global and building buses** deliver on the firing thread. A handler can therefore run on any colonist's thread, at the same time as other handlers, and must guard shared state with `synchronized`, as the handlers already do: tree and mine damage, `Restaurant.placeOrder`, `Treasury`, the scheduler.
- **Building events** may be fired while the building's or its inventory's lock is held. Keep building-bus handlers short and don't take other locks in them. A UI handler should only post work to `SwingUtilities.invokeLater`.
- **Colonist buses** are the exception: handlers always run on that Utopian's own thread, during their tick. Fire on them freely from anywhere.

## Adding things

- **An event on an existing bus:** write a record that implements the bus's marker interface, fire it with `bus.<area>().fire(...)`, and subscribe in that bus's handler class (or wherever cares).
- **A new area** (for example government or relationships): add a marker interface in `engine.event.domain`, then a field and accessor in `GameEventBus`. Add a handler class in `engine.event.handlers` and create it in `EventManager`.
- **A colonist event:** add an `Experience` record (a new kind needs its own sealed interface and a branch in `OpinionShaper` and `MoodShaper`; see `TOPICS_SYSTEM.md` and `MOOD_SYSTEM.md`), fire it with `am.experience(...)`, and subscribe in `Mind.subscribe` or in a `Noticer`.
- **A building event:** write a record that implements `BuildingEvent` and fire it with `building.events().fire(...)` where the change happens.
- **A local bus on another kind of object:** give it its own `EventBus` (handled at once) or `QueuedEventBus` (handled on the owner's thread when it calls `drain()`), with a marker interface for its events.
