# CLAUDE.md

Utopia: a text-based colony simulation in Java (Swing UI). All code is under `src/game`; the entry point is `game.GameLauncher`.

## Build and run

The code needs **JDK 25 or newer**: it uses statements before `super(...)` in constructors (flexible constructor bodies). The IntelliJ project is set to JDK 26. The build is Maven (`pom.xml`): sources are in `src`, tests in `test`.

```bash
mvn verify                  # compile, run tests (including a 7-day headless soak test on the default map plus a Park and staffed Cafe, `test/game/HeadlessWorld`), build target/utopia.jar
java -jar target/utopia.jar
```

Without Maven:

```bash
find src -name "*.java" > /tmp/srcs.txt && javac -d out @/tmp/srcs.txt
java -cp out game.GameLauncher
```

## Design docs

Read the relevant one before changing a system:

- [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md): project and architecture overview: packages, the tick, and how the main systems fit together. Start here.
- [`docs/EVENT_SYSTEM.md`](docs/EVENT_SYSTEM.md): the event buses: global domain buses (movement, map, environment, mine, engineering, economy...), each colonist's and each building's own bus, threading, and how to add an event or a bus.
- [`docs/COLONIST_ACTIONS.md`](docs/COLONIST_ACTIONS.md): how colonists decide and act each tick (ActionManager, ActionQueue, macro/micro actions, WorkAction hooks, adding a job).
- [`docs/BUILDING_SYSTEM.md`](docs/BUILDING_SYSTEM.md): build mode, Engineering Hub, building projects and the builder's work loop.
- [`docs/LUMBER_SYSTEM.md`](docs/LUMBER_SYSTEM.md): environmental objects and woodcutting.
- [`docs/MINING_SYSTEM.md`](docs/MINING_SYSTEM.md): the underground mine map and mining.
- [`docs/ECONOMY_SYSTEM.md`](docs/ECONOMY_SYSTEM.md): credits, wages, industry budgets, sale splits, the Exomarket and traders.
- [`docs/CRAFTING_SYSTEM.md`](docs/CRAFTING_SYSTEM.md): workshops (Factory, Crafts Area), Internal Markets, and desires (Utopians' mental notes that send them shopping).
- [`docs/TOPICS_SYSTEM.md`](docs/TOPICS_SYSTEM.md): topics: what Utopians remember and talk about, and how agreeing or disagreeing changes relationships.
- [`docs/SOCIAL_SYSTEM.md`](docs/SOCIAL_SYSTEM.md): how an interaction is chosen, jokes, gossip, and personality quirks.
- [`docs/MOOD_SYSTEM.md`](docs/MOOD_SYSTEM.md): moods: moodlets, emotions, what they change, and reactions to extreme emotions.

## Conventions

- Prefer small targeted changes over large rewrites.
- Colonists act through their `ActionManager`, the event bus and their own `MemoryMap`, never through `Colony` or the real `GameMap`.
- Key anything a colonist knows about by its `Ref` (`engine.colonist.mind`), not by name; see "The mind and its shared key" in `ARCHITECTURE.md`.
- Anything that happens to a Utopian that gives a topic, changes an opinion, affects mood or wakes a desire goes through `ActionManager.experience(...)` (or `Colonist.experience(...)` where only the Colonist is at hand) with a record from `engine.colonist.topics.experience` (one sealed interface per kind). It is fired on the Utopian's own bus and handled next tick by its subscribers: the `Mind` (topics via `OpinionShaper`, mood via `MoodShaper`, desire wake-ups) and the noticers. Add a reaction by subscribing (in `Mind.subscribe` or a `Noticer`); don't write straight into `TopicMemory`, `Mood` or `DesireSet`. See `docs/TOPICS_SYSTEM.md`.
- What a colonist decides each tick is a `Drive` (`engine.colonist.drives`), asked in order by `ActionManager`; add behaviour as a drive (or inside one), not as more code in `ActionManager`.
- To find people near a colonist use `ColonistAvatar.inReach()` (kept up to date as people move), not a scan of the tiles around them.
- Colonists tick in parallel groups (`ConflictGraph`), so objects shared between groups need `synchronized`.
- UI updates off the Swing thread go through `SwingUtilities.invokeLater`.
- No debug `System.out` output.
- Leadership (`ColonyLeadership`, the government classes, `Anarchy`) is due for a complete rework: leave it as it is and don't wire up `setLeadership` or `Government.assignJobs`.
