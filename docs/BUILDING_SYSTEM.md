# Building system & Engineering Hub

How the build pipeline and the Engineering Hub work. Checked against `EngineeringHub`, `BuildingProject`, `EngineerAction`, `ColonyEngineeringEventQueue`, `TileWindow` and `Colony`. Section 9 lists what is still missing.

## 1. Overview

The player never places a building directly. They put the map in build mode from an Engineering Hub, click an empty tile and pick a building. That creates a `BuildingProject` and registers it with that hub. Colonists with the **Engineer** profession (`EngineerJob`), staffed at the hub, then move the project through its stages: gather materials, recruit builders, build on site, finish.

Engineers aren't only builders: the hub also queues smelting and crafting orders from the nearest Factories and Crafts Areas, and an idle engineer takes whichever task suits them best (section 5). So nobody sits idle at the hub while a workshop has orders, or at a workshop while a project needs hands.

Hierarchy rule: colonists must not reference `Colony` or the real `GameMap` directly. They act through their `ActionManager`, the event bus, and their own `MemoryMap`.

## 2. Player flow

1. Player clicks an **Engineering Hub** tile. This opens its `TileWindow` and enters `BuildMode` with that hub as the active hub (`BuildMode.enter(hub)`); `GameWindow.updateBuildModeIndicator()` shows it.
2. While build mode is active, `MapPanel` highlights empty tiles (no building, no environmental object).
3. Clicking an empty tile in build mode opens the building picker: a menu of `BuildCategory` values, each listing its `BuildableBuilding` prototypes with their cost.
4. Picking a building calls `Colony.addProject(project, activeHub)`. It refuses if the tile already has a building, an environmental object or a project, or if `ColonyInvMap.canAfford` says the colony's stored materials can't cover the cost. On success the hub gets the project (`EngineeringHub.addProject`), the tile gets it (`Tile.setBuildProject`) and build mode exits.
5. Escape or "Cancel Build Mode" exits build mode.
6. A tile with a project shows a WIP marker on the map (`MapPanel`) and a "WIP" label in its `TileWindow`. The hub's panel (`EngineeringHubPanel`) lists its engineers and its three queues: building projects (stage and %), smelting and crafting orders (with who is on each).

## 3. Core classes

- **`EngineeringHub`** (an `EmployingBuilding`, 4 engineers by default; `new EngineeringHub(n)` for more). Keeps projects in a `Map<Progress, List<BuildingProject>>` plus a completed list, and one `WorkshopTask` list per workshop discipline (SMELT, CRAFT). All methods are `synchronized`.
  - `addProject(project)`: adds to COLLECTING.
  - `advanceProject(project, Progress)`: moves it to another list (DONE delegates to `completeProject`).
  - `completeProject(project)`: removes it from the lists, sets DONE, records it as completed.
  - `hasProjects()`, `isRecruting()`, `getHighPriorityProject(Progress)`, `getProjects(Progress)`, `getCompletedProjects()`.
  - `getProjectToHaulFor()`: highest-priority COLLECTING project with a material nobody is fetching.
  - `getProjectNeedingBuilders()`: highest-priority RECRUITING project with a builder vacancy, else a BUILDING one.
  - Workshop queues: `addWorkshopTask(request)`, `claimWorkshopTask(task, c)` (one engineer per order, at most `Workshop.MAX_ENGINEERS` = 2 per workshop), `releaseWorkshopTask(task, retryAt)`, `finishWorkshopTask(task)`, `getWorkshopTasks(discipline)`. Reading prunes unclaimed tasks whose order closed, and frees tasks whose engineer has left the hub.
  - `chooseTask(c, canHaul, canJoin, now)`: see section 5.
- **`ColonyEngineeringEventQueue`** (on `Colony`, `getEngineeringQueue()`). Placing an order at a workshop fires an `EngineeringRequest(workshop, order)` on the engineering bus; `EngineeringHandlers` submits it here and it goes to the **nearest** hub. With no hub, it waits until `Colony.addBuilding` adds one (`hubAdded`).
- **`Discipline`** (BUILD, SMELT, CRAFT) and **`SkillSet`** (`Colonist.getSkills()`): a level per discipline. Everyone is at 1 for now; the career feature will raise them.
- **`BuildingProject`**. Name, target tile, resulting building, priority.
  - Materials: required totals come from the building's `getNeededResources()` and are never mutated. Delivered goods go into a **partition** inventory (`getPartition()`), sized to the recipe's weight. `getStillNeeded()` compares the two using `Inventory.getByClass`; `isFullyStocked()` is true when nothing is missing.
  - Claims are per item **class**: `claimNextMaterial()`, `claimMaterial(Class)`, `releaseMaterial(Class)`, `hasUnclaimedMaterial()`. A claim stops two builders fetching the same material.
  - Builders: `addBuilder`, `removeBuilder`, `hasBuilderVacancy()`. Maximum builders is recipe weight / 50 (at least 1).
  - Work: `doWork()` adds one unit and returns true when done; `getWorkProgress()` is a percentage. Required work is recipe weight × 0.5 (at least 60 ticks).
  - State: `getProgress()` / `setProgress()`, `isCompleted()`.
- **`Progress`** enum: `COLLECTING`, `RECRUITING`, `BUILDING`, `DONE`.
- **`EngineerJob`** (the Engineer's `Job`). The projects an engineer is on (`addProject`, `removeProject`, `getTopProj()`, null when empty) and the workshop order they have claimed (`getCurrentTask()`).
- **`Engineer`** profession: `super("Engineer", EngineerAction.class, JobType.ENGINEER)`, paid by the Engineering industry.
- **`Restaurant`** (an `EmployingBuilding`, type RESTRAUNT) owns a **`Menu`**: entries of `(Preparable item, servings)`, servings at least `Menu.MIN_SERVINGS` (2), only items of the menu's kind (`PreparableCafe` for a `Cafe`). `ingredientTargets()` = servings × recipe, summed: what baristas keep in stock. Its panel (`RestaurantPanel`) edits the menu with dropdowns from `FoodRegistry` and shows stock against target. `Cafe` starts with Muffin and Smoothie and takes Baristas.
- **`ColonyInvMap`**. Colony-level view of stored items, used for the affordability check.
- **`BuildMode`**, owned by `Game` (`Game.getBuildMode()`). Whether build mode is on and which hub is active.

## 4. Project lifecycle

```
COLLECTING -> RECRUITING -> BUILDING -> DONE
```

- **COLLECTING.** Engineers at the hub claim one missing material each and fetch it from storage into the project's partition. When a fetch finishes and the project `isFullyStocked()`, that builder advances it to RECRUITING.
- **RECRUITING.** An engineer at the hub with no project of its own joins it (`addBuilder` + `job.addProject`). The first one to join advances it to BUILDING.
- **BUILDING.** More engineers can still join while there is a vacancy. Assigned engineers walk to the target tile and run a `ConstructAction` there, one `doWork()` per tick. The tile is the build site, not the hub.
- **DONE.** The engineer whose `doWork()` finishes the project calls `hub.completeProject(project)` and fires a `BuildingCompleteEvent` on the engineering bus. `EngineeringHandlers` handles it with `Colony.completeProject`: the building is placed on the tile and added to the colony, the tile's project is cleared and the partition's materials are used up. Each engineer then sees DONE on its next tick and removes the project from its job.

## 5. The engineer's work loop (`EngineerAction`)

`EngineerAction` is the Engineer's `WorkAction`, a `MacroAction`. Full steps are in `COLONIST_ACTIONS.md`; in short, each tick `updateQueue()` does one of:

1. Working a workshop order: wait for the nested `WorkshopTaskAction` (see `CRAFTING_SYSTEM.md`), then return to the hub.
2. A `FetchAction` running: wait; when it completes, release the material claim and advance the project to RECRUITING if it is now fully stocked.
3. Building: keep the `ConstructAction` going, or walk to the site of a BUILDING project. Leave a DONE project.
4. Not at the hub: move there.
5. At the hub: **`hub.chooseTask(...)`** scores every candidate and the engineer takes the best:
   - haul a material for a COLLECTING project (BUILD);
   - join a project that needs builders (BUILD), only with no project of their own;
   - a smelting or crafting order nobody is on, past its retry time, at a workshop with room (SMELT / CRAFT; claimed on the spot).

   Score = skill in that discipline × 100 + minutes the work has waited since an engineer first saw it (capped at 99). Skill decides; waiting breaks ties between equals; a full tie goes to the work queued first. A haul whose material is on search cooldown for this engineer is dropped and they choose again without hauling.
6. Nothing: "Waiting at hub" / "Idle at hub".

Shift handling: `canStopNow()` is false while a fetch is running or the workshop work can't stop (carrying, storing, mid-craft). On completion a pending material claim is released and an unfinished workshop order goes straight back to the hub's queue, so it isn't held overnight.

## 6. Action architecture it plugs into

See `COLONIST_ACTIONS.md` for the full model.

- `MacroAction.execute()` ticks its micro queue first, then calls `updateQueue()`, which decides what to queue and calls `setComplete(true)` when finished. Macros can queue other macros.
- `MicroAction`s are single steps: `MoveAction`, `CollectDeliveryAction`, `DepositDeliveryAction`, `ConstructAction`.
- Hauling uses `FetchAction`: a `SearchAction` to collect the goods, then a `DeliverAction` to the hub's partition. Leftovers the partition can't take are carried back to the storage they came from.
- `Inventory` supports transport claims (`claimTransport`, `releaseTransportClaim`, `hasAvailableType`) and `Delivery` objects (items, source, destination).
- Colonists tick in parallel groups from a `ConflictGraph`. Colonists sharing a tile or assigned building tick sequentially; shared objects such as the hub and projects are `synchronized`.

## 7. Conventions

- Prefer small targeted changes over large rewrites.
- Colonists act through events or their `ActionManager`, never through `Colony` or the real map.
- UI updates off the Swing thread go through `SwingUtilities.invokeLater`.
- No debug `System.out.println`.

## 8. The Utopilab

A buildable building (`engine.buildings.misc.Utopilab`, type `LAB`, Misc category, 80 Wood + 80 Stone) where the player designs new utopians and grows them for credits. It employs nobody.

- **Design** (`UtopianDesign`): name, sex, sexuality and every `PersonalityTraits` value (−100..100, starting at 0). Age is always 18 and they come out Unemployed.
- **Price**: 1000 credits base (`BASE_PRICE`). Every positive trait point counts as used; every point a trait goes below 0 gives one back. Used points past the free points (`FREE_POINTS`, 0 for now) and the points given back are bought: point *k* costs `10 + 5 × ((k−1) / 25)`. Used points are capped at the lab's `getPointCap()` (200). Paid from the player pool with `Treasury.spend`.
- **Growth tubes** (`GrowthTube`, a `Tickable` like `PlantIncubater`): one utopian per tube, 1440 ticks (24 in-game hours). The lab starts with one tube. When done, the tube fires `UtopianReady` on the population bus; `PopulationHandlers` calls `Game.spawnUtopian`, which builds the colonist with `ColonistGen.fromDesign`, places them on the lab's tile with an `ActionManager`, adds relationships, moves them into a free home and puts a Notable entry on the timeline.
- **Homes**: "Require a free home" (on by default). While on, Create needs a `Dwelling` with room, and a finished utopian waits in the tube (checking every hour) until a home is free or the player turns the requirement off.
- **Panel** (`UtopilabPanel`): needs the `Game`, so `TileWindow.resolveStatPanel` gets it through `Utopilab.getPanel(game)` instead of `buildPanel()`.
- **Later**: tube count and point cap are fields ready for building upgrades; skills can join the same points once skills are settled.

## 9. Known gaps

- Project priority (`setPriority`) is never set, so all projects have priority 0 and ties fall to list order.
- Skills are all 1: until the career feature raises them, choice falls to waiting time and queue order.
- Hubs can't be removed, so requests are never re-routed away from a hub.
