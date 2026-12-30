# How colonist actions and work run

Every tick, a colonist's `ActionManager` picks what matters and ticks its queue. Macro actions only decide; micro actions do the work, one step per tick.

## One tick, nested

1. **`GameClock.tick()`** (1 tick = 1 game minute). Runs due scheduled `Tickable`s (incubators, building completion) on the clock thread, then ticks every avatar. Colonists that could interact are grouped on one thread; groups run in parallel, so shared objects need `synchronized`.
2. **`ActionManager.run()`** (per colonist). The colonist's brain; it never does work itself.
   - a. Perceive: update the memory map (field of view), notice arriving home, then drain their own bus of everything experienced since last tick (see "Experiences" below).
   - b. Body (asleep too): social battery, hunger, the hunger effect, the `EffectsManager`.
   - c. Decide: ask the **drives** (`engine.colonist.drives`) in order; each may queue actions, and one returning true stops the rest (asleep colonists skip this).
   - d. Status = name of the queue's top action, then `queue.tick()`.
3. **`ActionQueue`**. Wraps each action in a `QueuedAction` with a priority and two flags. Each tick it promotes pending actions to active, executes every active one, and drops those whose `execute()` returned true. Holds, for example, SleepAction, ChitChatAction, ConsumeAction and the WorkAction.
4. **Macro action** (FarmAction, EngineerAction, other WorkAction subclasses). "Micros in a trench coat." `execute()` calls `updateQueue()`, then ticks its own queue. It is finished only when it calls `setComplete(true)`. WorkActions are queued non-interruptible so they are never bumped mid-job.
5. **Micro queue**. Same `ActionQueue` class, so macros nest: FarmAction queues a StoreAction, which queues its own Move/Collect/Deposit. SearchAction is a nested macro with its own micro queue (MoveAction, CollectDeliveryAction, DepositDeliveryAction).
6. **`MicroAction.execute()`**. One small step per tick that changes the world (MoveAction, PlantAction, ConstructAction). Returns `false` to keep running (Move steps one tile), `true` when done.

## The queue's rules

`new QueuedAction(action, priority, isParallel, isInterruptible)`

1. **Blocked:** if an active action is non-parallel and non-interruptible, only parallel actions may be promoted.
2. **Bumping:** a non-parallel newcomer removes active interruptible actions with lower priority. Nothing re-queues a bumped action, so a bumped macro loses its progress.
3. **Otherwise everything is promoted.** Several active actions all execute in the same tick; "parallel" only affects blocking and bumping.
4. **Higher number runs first** among pending actions. `peek()` returns the first active action, which becomes the colonist's status.
5. **Guards:** `isQueued(Class)` checks active and pending (subclasses count); `contains(action)` checks for that very action (a bumped one is gone). `getWork()` finds the current WorkAction.

## Priorities in use

The drives' priorities are constants in `drives.Priority` (FOOD 12, MOVE 10, REACTION 6, WORK 5, LEISURE 4, SOCIAL 3, SLEEP max).

| Action | Priority | Parallel | Interruptible |
|---|---|---|---|
| SleepAction | MAX_VALUE | no | yes |
| MoveAction (home) | 10 | no | yes |
| WorkAction | 5 | yes | no |
| ConsumeAction | 5 | yes | no |
| RecreationAction | 4 | no | yes |
| Desire action (ShopAction) | 4 | no | yes |
| ChitChatAction / CoworkerInteract | 3 | yes | yes |
| Search / Store / Tend (micro queue) | 100 | yes | yes |
| Move (micro queue) | 10-30 | mixed | yes |
| Collect / Deposit | 30 | yes | no |

## The drives, in order

`ActionManager` builds a `TickContext` once per waking tick (tiredness, "tired", "exhausted", on duty, hunger level, food on them, seeking food) and asks each `Drive` in this list. A drive that returns true ends the evaluation for this tick. State a drive needs between ticks lives in that drive: `WorkDrive` owns `workDone`, `LeisureDrive` the current leisure action, `HungerDrive` the last order tick. To add a drive, implement `Drive` and put it in `ActionManager`'s list at the right place.

| Drive | Does |
|---|---|
| `CollapseDrive` | COLLAPSED → sleep on the spot; stop. |
| `HungerDrive` | Eat, order at a restaurant, or go looking for food. |
| `LeisureDrive.windDown` | Tired or due at work → put leisure down. |
| `SleepDrive` | Exhausted → home; at home and not rested → bed; stop. |
| `ExtremeEmotionDrive` | Overwhelmed by an emotion → a way of coping that suits them; stop while it runs. |
| `WorkDrive` | Early leave, end of shift, quitting, setting off to work. |
| `LeisureDrive` | Off duty → a desire, or a park or cafe. |
| `SocialDrive` | Someone nearby → an interaction from `InteractionChooser`. |

In detail:

Tiredness is a `Tiredness` level from `Colonist.getTiredness()`: NIGHT_TIRED (energy under 400 + 2 x age, counts only 22:00-06:00), TIRED (under 200 + 2 x age), EXHAUSTED (under 100 + 2 x age), COLLAPSED (under 100). "Tired" below means NIGHT_TIRED at night or worse.

- **Collapsed** (`CollapseDrive`): COLLAPSED → ExhaustionSleepAction on the spot (wakes at 150 + 2 x age) and stop evaluating.
- **Hunger** (`HungerDrive`; `HungerLevel` from `Colonist.getHungerLevel()`; each level also does the ones below it): PECKISH (over 10) with food in the personal inventory → ConsumeAction, the one they fancy most (`FoodPreference`; a disgusted Utopian may refuse food they dislike until FAMISHED). HUNGRY (over 30), off duty, standing in a restaurant → OrderFoodAction (see "Ordering food" below), at most once per 60 ticks. FAMISHED (over 50) with no food on them and no recent failed FOOD search → once the WorkAction `canStopNow()`, end it (calling `setReminder()`, but without setting `workDone`, so they go back to work once fed) and put down any leisure that can be, then queue FoodSearchAction (nearest remembered restaurant first, then storage via SearchAction; found food goes into the inventory). While a food search is due or running: no sleeping at home, no new work, no leisure.
- **Leave leisure** (`LeisureDrive.windDown`): tired → end the leisure action and go home; work due → end it. Leisure is one slot, a RecreationAction or a desire action; a desire action only ends once its `canStopNow()` (not while carrying a purchase home). Leisure bumped off the queue counts as over.
- **Sleep** (`SleepDrive`): EXHAUSTED → go home, even mid-shift. At home with energy under 1000 (and not already rested enough for work, and not setting out for leisure) → queue SleepAction and stop evaluating. SleepAction wakes the colonist at 900+ energy with work due, or at 1000.
- **Extreme emotions** (`ExtremeEmotionDrive`): an emotion at 80 or more for 3 hours → one of the `EmotionReaction`s to it, chosen by fit (only WithdrawAction so far); at most one a day. Hunger and sleep interrupt it and it resumes. See `MOOD_SYSTEM.md`.
- **Work** (`WorkDrive`). *Early leave:* during the shift, if the WorkAction says `hasNothingLeftToDo()` → `setReminder()`, set `workDone`, go home if tired. *Shift over:* outside work hours, once `canStopNow()` → `setReminder()` (sets `workDone` if it returns true), complete the work, go home if tired. *Quitting:* gone unpaid too long, once the shift is wrapped up. *Work:* in work hours, not exhausted, with no WorkAction queued and `!workDone` → build one from `profession.getWorkAction()` by reflection and queue it.
- **Desires, then recreation** (`LeisureDrive`): off duty, not wrapping up a shift, no leisure running. Tired → go home. Otherwise the most urgent unblocked desire (`DesireSet.best`) is pursued if `DesireArbiter` prefers it (urgency ≥ social battery, plus how far their mood is under neutral; see `CRAFTING_SYSTEM.md`). Else head for the nearest remembered building of a `BuildingType.RECREATION` type (Park, Cafe) (RecreationAction); none remembered → record a failed search (6-hour cooldown) and go home.
- **Social** (`SocialDrive`): an interaction with someone awake within reach, in the same building (or both outdoors). `InteractionChooser` picks the first of an ordered list that wants to happen: a flirt, an argument, gossip, a joke, shop talk (CoworkerInteract, both in their shared workplace), else ChitChatAction. Jokes, gossip and quirks are in `SOCIAL_SYSTEM.md`. Needs the initiator's own social battery above 0 (unless the other is their spouse or family; the other's battery doesn't count, as nobody can see it), and the pair's `Relationship` cooldown for that interaction to have passed. The drive doesn't scan every tick (see "Reach" below): it looks at newcomers as they arrive, and at everyone in reach only when someone could next be free (the earliest cooldown from the initiator's side, someone's conversation ending, their own conversation ending) or every `RECHECK_TICKS` (15) for what nothing announces, such as someone waking up. ChitChat and CoworkerInteract are about a topic the initiator picks; see `TOPICS_SYSTEM.md`. A single adult attracted to the other may flirt instead (the other's interest is settled when it ends) (`FlirtAction`, also in `TOPICS_SYSTEM.md`), and a Utopian who dislikes the other (platonic −20 or below) may argue instead (`ArgueAction`, same doc).

### Experiences

Everything that happens to a Utopian (eating, a park visit, a paid hour, seeing a building, arriving home, the wallet changing) is an `Experience` record (`engine.colonist.topics.experience`), raised with `ActionManager.experience(...)` from any thread. It is fired on the Utopian's own bus (`ActionManager.events()`, a `QueuedEventBus<Experience>`), drained at the start of their next tick on their own thread. Its subscribers: the `Mind` (every experience to `OpinionShaper` for topics and opinions, then `MoodShaper` for mood; `Saw` and `WalletChanged` free blocked desires) and each `Noticer` for the experience types it subscribed to. See `EVENT_SYSTEM.md`. See `TOPICS_SYSTEM.md` and `CRAFTING_SYSTEM.md`.

### The body

Before the drives (every tick, asleep too): +1 hunger every 30 ticks, every 90 while asleep (and +1 per 5 energy spent, in `Colonist.modEnergy`). While asleep `Colonist.modHunger` won't raise hunger past 50, so nobody becomes famished in bed. Then `HungerDrive.updateEffect()` and the colonist's `EffectsManager` tick. FAMISHED with a failed FOOD search gives HungerEffect (a `WentHungry` experience every 60 ticks, which lowers mood), over 75 StarvationEffect (also −1 health / 60 ticks), over 90 ExtremeStarvationEffect (−2 health / 30 ticks instead); removed once hunger is 50 or less.

## Social battery

Max = 150 + EXTROVERSION (traits run -100 to 100, so 50 to 250). Starts full. Each interaction drains both participants by its `batteryCostPerTick()` every tick (down to 0); being the only Utopian on your tile recharges +1 every 10 ticks, asleep or awake. Only the initiator's battery decides whether an interaction starts, so a drained Utopian can still be drawn into one.

## Reach

Who is within one tile of a Utopian (any building, awake or not) is kept on their `ColonistAvatar` (`inReach()`), updated as people move rather than scanned for: each `Tile` knows its 3×3 neighbourhood, and `Tile.colonistEnter`/`colonistExit` add or remove the mover and everyone around, on both sides. That costs one pass over the people near a tile per step; standing still costs nothing. Newcomers are also kept (`takeNewcomers()`) for the social drive. Anything looking for someone nearby (the social drive, a customer looking for the barista, the barista for the customer, a shopper for the trader, the crowd count at a park) uses `inReach()` and filters by building.
## The work lifecycle

shift starts → queue WorkAction → work → nothing left / shift ends → `setReminder` → ToDo in memory → when due: `workDone = false`

A WorkAction subclass plugs into the manager through three hooks:

| Hook | Default | Meaning |
|---|---|---|
| `hasNothingLeftToDo()` | false | Leave the shift early. With the default, the colonist stays for the whole shift. |
| `canStopNow()` | false | Safe to stop at shift end (not carrying goods). **The default false means the shift never ends**, so override it. |
| `setReminder(building)` | false | Add a WORK ToDo and return true. Return false after early leave and `workDone` is never reset. |

## Adding a new job

1. Write the macro: extend `WorkAction`, implement `updateQueue()` (decide; guard every `queueAction` with `isQueued`), and override `canStopNow()`, `hasNothingLeftToDo()` and `setReminder()`.
2. Point the profession at it: `super("Miner", MiningAction.class, JobType.MINE);`
3. Add a `Job` subclass if it needs per-colonist state.

Work hours are per colonist: `Colonist.getSchedule()` is a `WorkSchedule` (hours `[start, end)` for each weekday 0–6), copied from `Profession.defaultSchedule()` whenever the profession changes, and `ColonistStatus.shouldWork` reads it. Change one colonist's hours by editing their schedule. Defaults: weekdays 1–5 08–18; farmers every day 08–22; baristas every day 14–22; unemployed never. Wages are paid per scheduled hour while the colonist has a workplace (see `ECONOMY_SYSTEM.md`); a colonist with over 24 unpaid hours quits once their shift is over.

## BaristaAction decides

1. Assigned building isn't a `Restaurant` → done. A fetch, move or PrepareAction is running → wait.
2. Orders (from the `BaristaJob`, oldest first), even after the shift ends: WAITING → `PrepareAction` (the item's `getPrepTicks()`; Muffin 10, Smoothie 7); READY → hand over if the customer is still in the restaurant (and fire `SALE` with the held payment), otherwise the food goes into the restaurant's inventory.
3. Shift over → nothing new. Not reported yet → Move to the restaurant.
3b. No orders and HUNGRY or worse, in the restaurant → a free staff meal: `chooseFor(barista, true)` picks it like any order (the `free` flag skips the price: staff meals cost nothing), it goes through `ORDER_PLACED` into their own job, is prepared as usual and eaten on the spot.
4. For each ingredient in `menu.ingredientTargets()` the restaurant is short of (and whose class search isn't on cooldown) → `FetchAction(ClassSearch(missing))` into the restaurant's inventory, one at a time.
5. Fully stocked → back to the restaurant, "Waiting for customers". `canStopNow()` is false while a fetch is carrying or an order is open.

## TraderAction decides

1. Assigned building isn't a `Market` → done. A fetch or move is running → wait.
2. At the Exomarket, sell whatever the market holds towards each open `SellOrder` (even after the shift ends): `Exomarket.sell` takes the goods and returns the credits (list price + export tax), then a `SALE` event shares them out by the market's split, the trader getting the seller's share (see `ECONOMY_SYSTEM.md`).
3. Shift over → nothing new. Not reported yet → Move to the market.
4. Oldest open sell order the market holds too little of, whose item search isn't on cooldown → `FetchAction(ClassSearch(shortfall))` into the market's inventory, one order at a time.
5. Nothing to fetch → back to the market, "Waiting for sell orders" (Exomarket) or "Waiting for customers" (Internal Market: Utopians drive the purchase with `ShopAction`/`BuyInteraction`; the trader only has to be on duty). `canStopNow()` is false while a fetch is carrying.

Workshop orders (`WorkshopTaskAction`) are described below and in `CRAFTING_SYSTEM.md`.

## Ordering food (`OrderFoodAction`)

Only queued at a manned restaurant that isn't the colonist's own workplace (staff eat staff meals). **Manned / on duty:** every tick a `WorkAction` runs, once the colonist has reached their assigned `EmployingBuilding`, it calls `markOnDuty`; `isOnDuty(c, tick)` is true while that heartbeat is at most 2 ticks old, and `isManned(tick)` while any of its staff are on duty. Staff visiting another building as customers are never on duty there.

1. Find staff on duty at this restaurant on the tiles around. None nearby (out fetching, or busy) → "Waiting for a barista", for up to the same patience as step 3. Gives up then, if the restaurant closes, or if it can make nothing.
2. `OrderInteraction` (customer = c1, barista = c2): 5 ticks; the keep-going roll gets +60 (`rollBonus()`), doesn't need social battery (`needsBattery()`), no relationship cooldown. Small relationship change either way: PROXIMITY +1, PLATONIC ± (both friendlinesses) / 40. Completed → `Restaurant.chooseFor(customer)` (most filling item in stock that their wallet can pay for) and an `ORDER_PLACED` event; `EventManager` calls `Restaurant.placeOrder`, which takes the price from the customer's wallet (held by the order, refunded on cancel), takes the ingredients out of stock and gives the `Order` to the restaurant and the barista's `BaristaJob`.
3. Wait for the food up to `60 × (200 + PATIENCE) / 200` ticks; then (or on leaving the building) cancel. A cancelled order that wasn't started gives its ingredients back; one already made stays in the restaurant.
4. Take the food and `ConsumeAction` it. `FoodSearchAction` orders this way at its restaurant stage (going straight on to storage if it's closed) and only goes on to storage if the customer wasn't served.

## FarmAction decides

1. Not on the farm → Move there.
2. Farm inventory ≥ 85% full → StoreAction food or seed to storage.
3. No seeds anywhere and free incubators → SearchAction for seeds (respecting the failed-search cooldown).
4. Free incubator and seeds on the farm → PlantAction.
5. Own incubators due → TendAction; mature ones whose yield fits (counting room already reserved by queued harvests) → HarvestAction. A harvest that no longer fits when it runs un-schedules itself so it is queued again later.
6. Leftover food → StoreAction; full storage waits 120 ticks before trying again.

## EngineerAction decides

The Engineer's WorkAction (`workAction/building/EngineerAction`). Engineers are staffed at an Engineering Hub and do building, smelting and crafting (see `BUILDING_SYSTEM.md`).

1. A `WorkshopTaskAction` running → wait for it (its name is the status); when it completes, clear the job's workshop task.
2. FetchAction running → wait; when it completes, release the material claim and move the project to RECRUITING if fully stocked.
3. ConstructAction queued → keep building; anything else in the micro queue (a Move) → wait for it.
4. Own project is BUILDING → Move to the site, then queue a ConstructAction there. Own project is DONE → leave it.
5. No hub assigned → idle. Not at the hub → Move there.
6. At the hub: `hub.chooseTask(...)` picks the most suitable work (skill first, then how long it has waited, then queue order):
   - HAUL: claim a COLLECTING project's next material and start a FetchAction into its partition. If that material's search is on cooldown for this engineer, release it and choose again without hauling.
   - JOIN: join a RECRUITING (first) or BUILDING project with a free builder slot; joining a RECRUITING project moves it to BUILDING.
   - WORKSHOP: the order is already claimed for them; set it as the job's task and queue a `WorkshopTaskAction` (priority 30, parallel, not interruptible).
7. Nothing → "Waiting at hub" / "Idle at hub".

`canStopNow()` is false while a fetch is running or the `WorkshopTaskAction` can't stop. `setComplete(true)` (shift over, food run) releases a material claim and hands an unfinished workshop order back to the hub straight away. The hooks for early leave and reminders keep their defaults.

## WorkshopTaskAction decides

A plain `MacroAction` (not a WorkAction) for one claimed workshop order (`workAction/crafting/WorkshopTaskAction`).

1. A fetch, store, Move or CraftAction running → wait.
2. Order closed (done or cancelled) → `StoreAction` its output once, then `hub.finishWorkshopTask` and complete.
3. Shift over → nothing new (EngineerAction ends it). Not at the workshop → Move there.
4. Workshop at least 85% full → `StoreAction` an output type (storage full → retry in 120 ticks).
5. One unit's inputs are here → `CraftAction`. Otherwise `FetchAction(ClassSearch)` for a missing input whose search isn't on cooldown.
6. Every missing input on cooldown → `hub.releaseWorkshopTask(task, now + SEARCH_COOLDOWN_TICKS)` and complete.

`canStopNow()` is false while carrying, storing or mid-craft.

## Generic macros

| Macro | Stages | Uses |
|---|---|---|
| SearchAction | COLLECTING → DELIVERING | Goes to the best storage it remembers (or wanders), collects up to the search quantity, then deposits at `search.getDest()` (optionally into a given inventory). A failure records a 6-hour cooldown. |
| StoreAction | COLLECTING → DELIVERING → RETURNING | Moves goods of one type from a building to storage; if storage is full, takes them back. |
| FetchAction | SEARCHING → DELIVERING → RETURNING | SearchAction, then DeliverAction to a given tile and inventory; leftovers the destination can't take go back to the storage they came from. `wasSuccessful()` reports whether anything arrived. |
| DeliverAction | n/a | Moves to the destination tile, then DepositDeliveryAction until the delivery is empty or the destination is full (`hasLeftovers()`). |

## Micro actions

| Micro | Each tick |
|---|---|
| MoveAction | One tile, x first then y, through the memory map; done on arrival. |
| CollectDeliveryAction | Takes one handful (handful ÷ item weight) into a Delivery; one tick. |
| DepositDeliveryAction | One handful into the target; done when empty or the target is full. |
| Plant / Tend / Harvest | Farm work on one incubator. |
| ConstructAction | Adds productivity to the project; the engineer who finishes it fires BUILDING_COMPLETED. |
| SleepAction, ConsumeAction | Queued by the manager directly, not by work. |

## Gotchas

- **Make `updateQueue` idempotent.** It runs every tick. Guard each `queueAction` with `isQueued`, or keep a reference to the action and check `getComplete()`, or you will queue duplicates.
- **Goods in transit.** Call `carries(delivery)` in a macro so carried goods show on the colonist; they are removed on `setComplete(true)`. Never let `canStopNow()` be true mid-trip.
- **Status text.** The colonist's status is the top action's name, so `setName(...)` inside a macro is how you show what it is doing.
