# Utopia — Project & Architecture Overview

Dec 7, 2026 · @Omar

## Overview

Utopia is a real-time colony simulation written in Java with a Swing interface. Autonomous colonists live, work, socialise and explore a tile map. The player watches them, inspects tiles and buildings, and orders new buildings.

Each colonist decides for itself what to do. It acts on its own remembered map of the world, not on the real map. The real world changes only through events.

What the simulation covers today:

- **Time:** one tick is one in-game minute, run every (toggled depending on debug needs) ms of real time. Work hours, sleep and day boundaries follow the in-game clock.
- **Work:** six working professions (Farmer, Engineer, Woodcutter, Miner, Barista, Trader) each run their own work loop. A Tribe Leader profession exists for government.
- **Needs:** energy (sleep at home), hunger (eat food from the inventory) and social contact (chats with nearby colonists).
- **Exploration and memory:** colonists see through field-of-view ray casting and remember what they saw, which can go stale.
- **Economy:** items, stacks, inventories, storage buildings and deliveries between buildings; credits, hourly wages, industry budgets and sales through cafés and the Exomarket (`ECONOMY_SYSTEM.md`).
- **Society:** personalities, relationships, romance, marriage, pregnancy and a basic tribal government.
- **World:** buildings, trees that regrow after felling, and an invisible 3D mine under the map.

The starting game is a 35 × 25 map with a Farm, Lumber Mill, Mine, Engineering Hub, Exomarket and a Storage holding 10 seeds and 50 food bars. Seven colonists start: two farmers, two engineers, a woodcutter, a miner and a trader, each with a house and 100 credits; the player has 1000 credits.

## Source layout

All code sits under `src/game`, about 11,300 lines of Java in two top-level packages: `engine` (the simulation) and `windows` (the Swing UI). `GameLauncher` builds a `Game` and opens the window.

| Package | Responsibility | Key classes |
| --- | --- | --- |
| `game` | Entry point | `GameLauncher` |
| `engine` | Root of the simulation: owns the map, colony, clock and event bus | `Game`, `Colony` |
| `engine.time` | Clock, scheduling of timed objects, parallel tick grouping | `GameClock`, `TickScheduler`, `ConflictGraph`, `GameTime`, `Tickable`, `TickListener` |
| `engine.event` | Event bus and the handlers that change the real world; the event records are in `events` | `GameEventBus`, `EventManager`, `GameEventType`, event records |
| `engine.map` | The real map and each colonist's remembered map | `GameMap`, `MemoryMap`, `SearchTile` |
| `engine.map.tiles` | Tile kinds and snapshots of what a colonist saw | `Tile`, `MemoryTile`, `FogTile`, `BuildingSnapshot`, `EnviroSnapshot`, `Coords` |
| `engine.colonist` | The colonist, its body on the map and its decision-maker | `Colonist`, `ColonistAvatar`, `ActionManager`, `ColonistStatus`, `Pregnancy`, `ColonistGen` |
| `engine.colonist.memory` | Memory, field of view, searches and to-do reminders | `ColonistMemory`, `FOVCalculator`, `MineMemory`, `ToDo`, `Search*` |
| `engine.colonist.mind` | The shared key for everything a colonist knows, one view over it, and the colonist's inbox of experiences | `Ref`, `Mind` |
| `engine.colonist.drives` | What a colonist weighs up each waking tick, in order | `Drive`, `TickContext`, `HungerDrive`, `SleepDrive`, `WorkDrive`, `LeisureDrive`, `SocialDrive` |
| `engine.colonist.topics` | What colonists remember and talk about (see `TOPICS_SYSTEM.md`) | `Topic`, `TopicMemory`, `Subject`, `TopicExchange` |
| `engine.colonist.topics.experience` | What happens to a colonist that gives a topic or moves an opinion: one sealed interface per kind, applied by `OpinionShaper` | `Experience`, `FoodExperience`, `VenueExperience`, `WorkExperience`, `WorldExperience`, `OpinionShaper` |
| `engine.colonist.desires` | Wants beyond survival: indefinite mental notes, what notices them and when they're pursued | `Desire`, `DesireSet`, `BucketedDesireSet`, `Noticer`, `NoticerRegistry`, `DesireArbiter`, `FurnishHomeDesire` |
| `engine.crafting` | Workshop recipes and work orders | `Recipe`, `RecipeBook`, `CraftOrder` |
| `engine.colonist.career` | Professions and jobs | `Profession`, `ProfessionRegistry`, `Farmer`, `Engineer`, `Woodcutter`, `Miner`, `TribeLeader`, `Job` |
| `engine.colonist.personality` | Traits, quirks and preset personalities | `Personality`, `PersonalityTraits`, `Quirk`, `PersonalityFactory` |
| `engine.actions` | Everything a colonist or the colony can do | `ActionQueue`, `QueuedAction`, macro, micro, work and interaction actions |
| `engine.buildings` | Base building classes, the build menu and construction projects (`projects`); concrete buildings in `workplaces` (Farm, Mine, Lumber Mill, Engineering Hub, Tribe Centre, plant incubators), `dwelling` (House), `recreation` (Cafe, Park) and `misc` (Storage) | `Building`, `EmployingBuilding`, `Dwelling`, `StorageFacility`, `Farm`, `EngineeringHub`, `BuildingProject`, `PlantIncubater` |
| `engine.environment` | Trees and other map objects | `EnviroObject`, `Tree`, `OakTree`, `BirchTree`, `GrowingTree` |
| `engine.mine` | The invisible 3D mine | `MineMap`, `MineTile`, `CaveTile`, `MineTileGen` |
| `engine.economy` | Credits: player pool, industry budgets, wages, wallets, sale splits, market prices | `Treasury`, `Payroll`, `Wallet`, `SaleSplit`, `Industry`, `PriceList` |
| `engine.inventory` | Items, stacks, inventories and deliveries | `Item`, `ItemStack`, `Inventory`, `Delivery`, `ColonyInvMap`, `Resources` |
| `engine.relationships` | Colonist-to-colonist relationships | `Relationship`, `RelationshipSet`, `RelationshipManager`, `RelationshipType` |
| `engine.government` | Leadership and government types | `ColonyLeadership`, `Government`, `TribalGovernment`, `Anarchy` |
| `engine.modes` | Global UI modes | `BuildMode`, `AssignMode` (Colonist Stats "Assign on map": the next workplace clicked on the map becomes the Utopian's job; Esc cancels) |
| `windows` | Swing UI: main window, map, colonist list, relationships, tile and building panels | `GameWindow`, `MapPanel`, `ColonistsWindow`, `RelationshipPanel`, `TileWindow`, `buildingPanels.*` |

Design docs are in `docs/`: this overview, `COLONIST_ACTIONS.md`, `ECONOMY_SYSTEM.md`, `CRAFTING_SYSTEM.md`, `BUILDING_SYSTEM.md`, `LUMBER_SYSTEM.md` and `MINING_SYSTEM.md`. Older design notes sit next to the code as plain-text files, for example `actions/Macro vs Micro Actions` and `map/MemoryMaps`.

## Architecture

`Game` is the root object. It owns the real `GameMap`, the `Colony`, the `GameClock` and the `GameEventBus`, and the Swing UI reads from it. The key rule: colonists decide using their own memory and change the real world only by firing events.

Each tick the clock wakes any due timers, then builds a conflict graph so colonists that share a tile or building run on the same thread and groups run in parallel. Each colonist's `ActionManager` picks what to do, and its actions read the colonist's `MemoryMap` for paths and searches. When an action needs to move, look, chop, mine or finish a building, it fires an event; `EventManager` applies it to the map, mine, colony or clock. Vision events write what the colonist sees back into its memory.

One tick, in order:

1. Advance the clock by one minute and update the map's time.
2. `TickScheduler` runs every due `Tickable` (plant incubators, regrowing trees) and reschedules those that ask for it.
3. `ConflictGraph` groups colonists by shared tile and assigned building.
4. Each group runs on a thread pool; each colonist's `ColonistAvatar.tick` runs its `ActionManager`, then updates its status.
5. Tick listeners fire, which refreshes the UI.

Shared state that parallel groups can touch is guarded: the scheduler, memory maps, tree and mine damage, project material claims and conversation claims are synchronized.

## Key mechanics

### Colonist: data, body and mind

A colonist is split into three objects. `Colonist` holds the data: name, age, energy, hunger, health, profession, assigned building, dwelling, personality, relationships and a 100-slot inventory. `ColonistAvatar` is the body on the map; it knows its current tile and status. `ActionManager` is the decision-maker; it owns the action queue, the memory (and through it the `Mind`) and the drives.

Each tick, `ActionManager.run` does this:

1. Perceive: observe the surroundings (field of view into memory; who is within one tile is kept up to date as people move, see "Reach" in `COLONIST_ACTIONS.md`), then `Mind.absorb` the experiences raised since last tick (topics and opinions, then desires).
2. Body: hunger, social battery and effects, asleep or awake.
3. If awake, ask the drives in order (`engine.colonist.drives`): collapse, hunger, winding down leisure, sleep, work, leisure, social. See `COLONIST_ACTIONS.md`.
4. Tick the action queue.

### Actions: macros, micros and the queue

Every action extends `ColonistAction`, whose `execute()` returns true when it is done. Actions are wrapped in a `QueuedAction` with a priority, a parallel flag and an interruptible flag. `ActionQueue` promotes pending actions to active ones, lets a higher-priority action bump an interruptible one, and runs everything active each tick.

- **Micro actions** do one concrete step: `MoveAction`, `PickupAction`, `DropAction`, `CollectDeliveryAction`, `DepositDeliveryAction`, `CheckAction`, `SleepAction`, `EatAction`, plus work steps such as `PlantAction`, `TendAction`, `HarvestAction`, `ChopAction`, `MineAction` and `ConstructAction`.
- **Macro actions** hold their own micro queue and decide which micro to queue next in `updateQueue()`. The design note calls them "multiple micros in a trench coat". `SearchAction`, `EnviroSearchAction`, `FetchAction`, `DeliverAction`, `StoreAction` and `DropOffAction` are the shared macros.
- **Work actions** are macros with shift hooks: `hasNothingLeftToDo()`, `canStopNow()` (false while carrying goods) and `setReminder()` (record when work is next needed).
- **Interactions** (`ChitChatAction`, `JokeAction`, `GossipAction`, `FlirtAction`, `DateAction`, `ProposeAction`, `MarryAction`, `IntercourseAction`, `WorshipAction`, `LeaderSpeech` and others) involve two colonists, run for a fixed duration and change both relationships. `claim()` reserves both colonists so a pair has only one conversation at a time.
- **Colony actions** (`AssignAction`, `BuildAction`) act on the colony as a whole.

Because a macro keeps its own queue, a distracted colonist can set work aside and later pick it up where it left off.

### Professions and work loops

`ProfessionRegistry` maps each profession name to an instance. Each profession names its work action class and job type; `ActionManager` creates the work action by reflection when work hours start. Each colonist has their own `WorkSchedule` (a 7-day × 24-hour grid, editable in the Advanced Stats view), reset to the profession's `defaultSchedule()` when the profession changes. Default work hours are 08:00 to 18:00 on weekdays 1 to 5; farmers may work 08:00 to 22:00 every day but only go in when a reminder is due; baristas work 14:00 to 22:00 every day.

| Profession | Work action | Workplace | Loop |
| --- | --- | --- | --- |
| Farmer | `FarmAction` | Farm (2 workers) | Store goods when the farm is 85% full, search for seeds if none, plant, tend and harvest own incubators. |
| Engineer | `EngineerAction` | Engineering Hub (4 workers) | Wait at the hub and take the most suitable task from its three queues: haul a missing material into a building project, join a project and build on site, or work a smelting or crafting order at its workshop (`WorkshopTaskAction`). See `BUILDING_SYSTEM.md` and `CRAFTING_SYSTEM.md`. |
| Woodcutter | `WoodCutAction` | Lumber Mill (2 workers) | Find a remembered or new tree, chop it, carry wood to the mill, move it to storage when the mill is nearly full. |
| Miner | `MiningAction` | Mine (2 workers) | Enter the mine at depth 0, follow previous tunnels to a dead end, mine, carry stone, ore and gems out. |
| Trader | `TraderAction` | Exomarket or Internal Market (2 workers) | Fetch goods the player put up for sale from storage into the market; sell them to outside buyers (Exomarket) or wait for Utopians to buy them (Internal Market). Each sale is split between player, trader and industries. |

Woodcutters and miners drop off everything they carry at storage at the end of their shift.

### Memory, fog and search

Each colonist has a `MemoryMap`, a subclass of `GameMap` that starts with only the spawn tile known. Unseen tiles are `FogTile`s; seen tiles are `MemoryTile`s. The map grows as the colonist sees further.

Vision is ray casting on the real map, stopped by tiles that block vision. Memory keeps snapshots of buildings and environment objects by type, so a search can ask "what trees do I remember?". Memory is only corrected when a tile is seen again, so a woodcutter can walk to a tree someone else already felled.

**The mind and its shared key.** Everything a colonist can know about has a `Ref`: identity only (a building, environment object or colonist by id, an item by name, a topic category). Every store keys by it, so the same thing is found everywhere from one key, and two colonists' Refs for the same thing are equal. The stores stay separate, each laid out for its job:

| Store | Where | Layout |
|---|---|---|
| Building / environment snapshots | `MemoryMap` | `BuildingType` / `EnviroType` → `Ref` → snapshot, plus a flat `Ref` index |
| Topics | `Colonist.getTopics()`, `Relationship.getTopics()` | `Ref` → topic, plus an active index |
| Relationships | `Colonist.getRelationships()` | the other colonist's `Ref` → relationship (not their name: names repeat) |
| Desires | `ColonistMemory.getDesires()` | by key, bucketed by blocker, plus a `Ref` index (`Desire.subject()`) |

`Mind` (`ColonistMemory.getMind()`) holds the four. Code with one job uses one store: a search for a type of building only touches the snapshots. `Mind.about(ref)` answers "what do I know about this one thing" with a hash lookup in each store; nothing is copied or merged.

`MemoryMap` also does pathing: `firstStep` finds the next step of the shortest known path round remembered obstacles, and `nearestFrontier` finds the nearest known tile next to unexplored ground. `ColonistMemory` records each search's result with a 6-hour cooldown, and keeps `ToDo` reminders for work.

### Items, inventory and deliveries

Items are classes (`Wood`, `Stone`, `CopperOre`, `IronOre`, `GoldOre`, `Ruby`, `Diamond`, `UberrySeed`, `Utopiberry`, `UtopiaBar`) grouped by `ItemType`: FOOD, MEDICINE, SEED, RESOURCE, ORE and GEM. They are held in `ItemStack`s inside an `Inventory`.

Goods moved for work travel in a `Delivery`, kept apart from the colonist's own items so they are never mixed. `ColonyInvMap` totals what all storage buildings hold, so the colony can refuse projects it cannot afford. It does not collect materials; engineers do.

### Buildings and construction

`Building` has a storage size and a `BuildingType` (workplace, restaurant, social, dwelling, storage, government); the type also decides its build-menu category, and `BuildingType.RECREATION` is what colonists look for when relaxing, so a Cafe and a Park look the same to them. Buildings people can be assigned to work at extend `EmployingBuilding`, which adds the worker list, a worker limit and each building's own `canAssign(Colonist)` rule (Farm, Lumber Mill, Mine, Engineering Hub, Tribe Centre). Dwellings (House), storage and recreation (Park, Cafe) are plain buildings with no workers.

A `BuildingProject` lives on the Engineering Hub. Engineers claim missing materials so two never fetch the same thing, deliver them into the project, then do the work: 0.5 work ticks per unit of material weight. When it finishes, a `BUILDING_COMPLETE` event places the building on the map.

Farms grow plants in `PlantIncubater`s, which the clock ticks every 60 minutes. A plant needs tending on a schedule with a daily allowance, and dies after 1,440 minutes (one day) of neglect.

### Environment and the mine

Trees (`OakTree`, `BirchTree`) have health, wood per chop and a regrowth time by class. A felled tree becomes a `GrowingTree`, scheduled on the clock to turn back into a tree. Trees block movement and vision.

The `MineMap` is an invisible 35 × 25 × 50 grid under the map. `MineTileGen` gives each tile 25 items when the map is made, rolling once per tile:

| Depth (z) | Roll table | Items per tile |
| --- | --- | --- |
| 1–25 | 30% copper, 25% iron, 15% gold, rest stone | 5 ore and 20 stone, or 25 stone |
| 26–50 | 20% diamond, 10% ruby, 15% gold, 15% iron, rest stone | 5 ore or gem and 20 stone, or 25 stone |

A basic miner takes 2 in-game days to break a tile; several miners can share one tile's health. Mined tiles become `CaveTile`s that miners walk through later, and miners remember only the cave tiles they mined or saw.

### Society and government

A `Personality` scores seven traits (friendliness, humour, influence, romance, sensitivity, extroversion and patience) and holds a set of yes-or-no quirks (see `SOCIAL_SYSTEM.md`). `PersonalityFactory` has presets such as `futureDictator`, `funGuy` and `perfectionist`. Relationships are per pair and typed as platonic, familial, romantic, sexual, admiration or proximity.

An awake colonist may start a chat with someone within one tile of them, in the same building or both outdoors, once the pair's cooldown has passed. Chats last 5 to 20 ticks depending on both colonists' sociability. Romance can lead to marriage and pregnancy, and newborns get generated names.

`ColonyLeadership` starts in `Anarchy`. `setLeadership` picks the most favoured living colonist as Tribe Leader and switches to `TribalGovernment`, which assigns unemployed adults to farms when food runs short. `GovernmentType` also lists democracy, monarchy, council, theocracy, fascism, socialism and communism, not yet built.

### User interface

`GameWindow` opens a Swing frame titled "Utopia" with a stats row, a view dropdown, "End Turn" (one tick) and "Auto Run" (start the clock). Views are `MapPanel`, `ColonistsWindow` and `RelationshipPanel`. Clicking a tile opens a `TileWindow` showing its contents, building panels such as `FarmPanel` and `IncPanel`, and a categorised build menu that creates projects. UI panels refresh as clock `TickListener`s.

### Timeline

`Timeline` (`engine.event.timeline`, owned by `Game`) records what colonists do as `TimelineEntry` objects (time, `Importance`, colonist, text), received as `TIMELINE` events on the bus. Moves come from the existing `COLONIST_MOVE` event. Levels, lowest first: Minute (moves, chops, pickups), Personal (eating, sleep, chats, work), Notable (relationship type changes, going hungry), Important (finishing a building, a failed food search), Urgent (starving, collapsing).

- An action goes on the timeline by overriding `ColonistAction.timelineText()` (null means not recorded) and `timelineImportance()`. Each `ActionQueue` knows its owning `ActionManager`, which records an action when it finishes, micros inside macros included. For anything else, call `ColonistAction.record(...)` or `ActionManager.record(...)`.
- Minute entries are kept in a separate advanced log, so they never push main entries out. Each log keeps the newest 5,000 entries.
- The `TimelinePanel` to the right of the map shows Personal and above, with a tick box per importance level (any mix can be shown) and an All Utopians / Current Utopian switch; Current follows the colonist picked in the colonist window's dropdown. The "Advanced Timeline" view shows the Minute log.

## Open work and observations

The annotations show a codebase mid-refactor toward macro/micro actions and memory-only map access. These points come from the notes and the current code.

**Planned or in progress, per the annotations**

- **Map access overhaul.** `Map/MASSIVE OVERHAUL…` asks for colonists to stop touching the real map directly. Movement, vision, tree and mine changes now go through the event bus; the note weighed that against one event that hands each colonist its 3 × 3 interactable tiles. That event (`COLONIST_OBSERVE`) is gone: tiles now keep each avatar's reach up to date as people move.
- **Movement rework.** `actions/queue/Rework destination` describes a `MoveManager` with a path queue. The later `Macro vs Micro Actions` note expects macros to make it obsolete; `MoveManager` is still in the source.
- **Search as an inverted delivery.** `Map/Search Tile` describes a `SearchTile` as an imaginary destination for "I know what, not where" jobs. `Search deliver macros` describes `FetchAction` wrapping search and delivery so origin and destination stay in one place.
- **Smarter colony inventory.** `ColonyInvMap` has a TODO to index resources by building, so colonists know where to look first.
- **Future features.** Mine tile types with guaranteed drops, miner skill and tools, world generation to replace hard-coded tree placement, rock objects for mining, and the unbuilt government types.

**Observed in the code**

- Nothing calls `ColonyLeadership.setLeadership` or `Government.assignJobs`, so the colony stays in Anarchy. This is deliberate for now: leadership will be reworked.
- `Leader` and `Following` exist but are not registered or used.
