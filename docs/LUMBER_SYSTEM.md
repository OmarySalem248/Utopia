# Environmental objects & woodcutting: architecture brief

Design intent from the game's author. Follow it as written. Anything not stated here is listed under "Open points" for the author to decide. Do not invent behaviour for those. Read `BUILDING_SYSTEM.md` and `COLONIST_ACTIONS.md` first for the action model (macro/micro, ActionQueue, WorkAction hooks).

## 1. Environmental objects

- A new class family for physical, non-building things on the map, such as trees and rocks. They occupy tiles the way buildings do.
- They are typed by an enum (for example `TREE`, and later rock types). The type is the key used for searching and for memory.
- Each object has **health** and a **yield**. Both depend on the type of tree (different tree types, different health and yield).
- A tile can hold an environmental object, in the same way a tile can hold a building.

## 2. Memory

- Colonists remember environmental objects, following the same pattern as building snapshots in the `MemoryMap`.
- Memory is indexed by environmental object type so a search can ask "what trees do I remember?".
- Searches already record success and failure per search target in memory. Environmental searches should use the same mechanism.

## 3. EnviroSearchAction

- A macro action for finding environmental objects, parameterised by the object type (`TREE` for woodcutters).
- It follows the existing `SearchAction` pattern: use remembered objects first. Only when nothing suitable is remembered nearby does the colonist leave and explore, using `MoveAction` through the memory map.
- A search that finds nothing is recorded in the colonist's memory like other failed searches.

## 4. Woodcutter work loop (a `WorkAction` / macro)

1. Report to the lumber mill (the work building).
2. If the colonist remembers a nearby tree, go to it. If not, leave the mill and run `EnviroSearchAction` for `TREE`.
3. At the tree, cut it. Cutting reduces the tree's health. When it is felled, the tree's yield becomes wood items.
4. Carry the wood back to the lumber mill and deposit it into the mill's inventory.
5. **Only if the lumber mill is nearly full**, take wood to the nearest storage building (reuse the existing store/deliver macros and the near-full pattern from `FarmAction`).
6. **End of work time:** the woodcutter drops off any resources they are carrying at storage regardless of how full the mill is. The same rule applies to miners.

## 5. Fit with existing systems

- Cutting is a micro action (one step per tick), queued by the woodcutter macro with the usual `isQueued` guards.
- Wood is an item with an `ItemType`, carried in a `Delivery` like other goods, using the existing transport-claim and delivery system.
- The woodcutter implements the standard `WorkAction` hooks: `hasNothingLeftToDo()`, `canStopNow()` (not while carrying wood), and `setReminder()`.
- Colonists must not touch the real map or `Colony` directly. Environmental objects are observed through the field-of-view / memory-map path, and changes (a tree felled) go through the event bus.
- Parallel ticking applies: anything shared between colonists (two woodcutters targeting one tree) must be synchronized or conflict-checked.

## 6. Decisions on the previously open points

- **Felled tree:** the tile gets a separate **growing-tree** environmental object (a regrowth stage), not an empty tile. Its growth time depends on the tree class. When growth finishes it fires a `TreeGrownEvent` on the environment bus and the map swaps it back for a normal tree (see `EVENT_SYSTEM.md`).
- **Shared trees:** two or more woodcutters may work on the same tree at once. Damage to its health must be thread-safe (colonists tick in parallel groups).
- **Blocking:** environmental objects block movement and field of view like buildings do. Pathing (`MoveAction`) and ray casting must treat them as obstacles.
- **Placement:** hard-coded when the map is created. World generation is a later feature, so keep placement behind one method that worldgen can replace later.
- **Stale memory:** a colonist keeps remembering a tree as it was until the tile re-enters their field of view, and only then is the memory updated. A woodcutter can therefore walk to a tree that has already been felled by someone else. Memory is only corrected by observing the tile again.

## 7. Still open

- How the same class family extends to mining rocks (author to decide later).
