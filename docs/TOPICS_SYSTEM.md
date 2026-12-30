# Advanced socialising: Topics

Design intent from the author. Follow it as written. Anything not stated is under "Open points" for the author to decide. Do not invent behaviour for those. This extends the social system in `COLONIST_ACTIONS.md` (social battery, extroversion, interactions) and the existing interaction actions (`ChitChatAction`, `FlirtAction`, `DateAction` and others). Read `COLONIST_ACTIONS.md` for the action model. Colonists are called Utopians in game.

## 1. The Topic class

A new class, `Topic`. Topics are stored in a Utopian's **memory after they do something**. Fields:

| Field | Meaning |
|---|---|
| Subject | Literally any object in the game that a Utopian can interact with (a specific building, a tree, another Utopian, an item). |
| Description | What the topic is about, in general terms. |
| Privacy | How freely the Utopian shares it. 0 means "you can tell everyone". |
| Pleasantness | How pleasant the topic is to talk about. |
| Potency | How much it is on the Utopian's mind (see below). |
| Opinion | What the Utopian thinks of the topic. Influenced by their personality and experience. |

**Scale:** privacy, pleasantness, opinion and potency all range from **-100 to 100**.

- **Opinion** is the Utopian's own view of the topic.
- **Pleasantness** is a universal property of the topic itself, the same for everyone. Example: talking about their sex life is very unpleasant to discuss, but a Utopian can still hold a high opinion of it.

### Potency
- Starts at a **fixed value by how the Utopian got the topic**: **50 for doing** something, **10 for seeing** it, **5 for hearing** about it. Some events, such as marriage, can give extremely high starting potency.
- **Decreases by 1 every 10 ticks.** (Was every tick; changed by the author so topics last longer.)
- **Being brought up in conversation stalls the decay** (author's addition): potency holds for a while, then decays as before.
- **Increases when the topic is reignited**, by **10 for doing**, **5 for seeing**, **1 for hearing**.
- When potency reaches 0 the topic is **not removed from memory**, but it is not used as a conversation piece unless it is **reignited**.
- **All methods of reigniting count as external**: hearing about the subject, seeing it, doing it again, being asked about it.
- **Memory limit:** a Utopian's topics hold a **total potency of 2000**. No topic is ever dropped, and the total can technically exceed 2000. Once at the limit, **no new topics can be added unless their starting potency is really high** (for example marriage).
- **Source of topics:** all of them, whether the Utopian did something, saw it, or was told about it. **Doing has a much higher potency** than seeing or hearing (see the numbers above).

### Worked example (from the author)
| Field | Value |
|---|---|
| Subject | The specific Park the Utopian went to (Utopians can have different thoughts on different parks) |
| Description | The Park |
| Privacy | 0 |
| Pleasantness | 80 |
| Potency | 50 at first (doing) |
| Opinion | Starts at 60; negative experiences at the park can decrease it |

## 2. Choosing a topic for an exchange

- Candidates are **filtered by privacy and by how close the two Utopians are**, then **weighted by potency**.
- There are **two sources** of topics:
  1. The Utopian's **main memory**: generic topics.
  2. Topics stored **within a specific relationship**: things they talk about with that specific other Utopian.
- Topics already discussed in a relationship are stored in it. **Unless there are no other options, the Utopians try new topics.**

## 3. Effects on relationships

The outcome of an exchange depends on both Utopians' opinions of the topic. Author's examples:

- A talks to B about the Park. B has no opinion, so **a new topic is created in B's memory**.
- A starts a conversation about the Park, and both have a good opinion of nature: **platonic value increases**.
- A starts a conversation about work, and both have a low opinion of it: **platonic value goes up** (bonding over hatred).
- A starts a conversation about space; A loves it, B hates it: **platonic value goes down**.
- A flirts with B by making B's eyes the topic. This is a **topic specific to that relationship**. Depending on factors, the flirting succeeds.

### How opinions change the relationship
- The platonic change uses the **existing formula**, which already depends on the relationship and personalities.
- On top of that, **10% of the difference between the two opinions is removed**. Close opinions cost little; opposed opinions cost more.

### Relationship-specific topics
- **Everything a Utopian notices or experiences that is specific to another Utopian** is a topic specific to that relationship.
- **Every conversation about a generic topic becomes a topic in the relationship.**

### Not part of this build
- The earlier note about decreasing platonic gain from interactions that are not explicitly friendly is **dropped**. The addition of **likes and dislikes** is expected to solve the "best friends with everyone" problem.

## 4. Fit with existing systems

- Topics hang off the Utopian's memory (`ColonistMemory`), and relationship-specific topics hang off the relationship (`Relationship` / `RelationshipSet`).
- Interactions (`ChitChatAction` and the other two-colonist interactions) pick a topic when they run, and use opinions to change relationship values.
- Potency ticking every tick for every topic of every Utopian is a per-tick cost. Colonists tick in parallel groups, and an exchange touches two Utopians' memories, so shared state needs thread-safe handling.
- Colonists never read the real map or `Colony` directly. A topic's subject reference must work with the memory-map approach (colonists remember what they saw, and memory can go stale).
- The social battery (`COLONIST_ACTIONS.md`) still limits who a Utopian can interact with.

## 5. Decisions

- **Flirting** uses relationship-specific topics (ported; `DateAction` is still commented out).
    - A flirt is about a **feature** of the other Utopian ("Jeff's eyes"): `Ref.feature(utopian, name)`, kept in the flirter's relationship topics, not their generic ones. The list of features is a placeholder (`FlirtAction.FEATURES`: eyes, smile, laugh, voice, hair).
    - Choosing: a feature already noticed but not yet flirted about; else a newly noticed one (seeing: potency 10); else any still on their mind; else one noticed again.
    - First the other's reception (`FlirtAction.receptive`): if they aren't attracted to the flirter (sexuality), are family, are taken (unless an Adulterer), or the age gap is wrong (the original rules: within 3 years, both over 35, or both over 25 and within 7), the flirt is **rejected**. The flirter's romantic value drops by 5; the other's doesn't change.
    - Otherwise, success is the original roll, unchanged (plus 10 for a Seductive flirter): d100 + both romantic values + the flirter's romance / 10; over 90 lands, 80 to 90 comes across as creepy. A success early in a romance (both romantic values adding up to under 40) raises both by 20 and platonic by 1; later ones by 5. No opinion gap applies. (The original added the success platonic +1 to the flirter's side twice; it now goes to each side once.)
    - Afterwards the feature is stalled in the flirter's mind and recorded as discussed in both relationships. Features are flirting material only: chats and shop talk (`TopicExchange.choose`) and arguments never pick them.
    - Who flirts: only what is in the flirter's own mind counts (`FlirtAction.wantsToFlirt`). Both are of age (18 or over, so a Utopian fresh from the Utopilab counts). The flirter is attracted to the other by their own sexuality, the other isn't family, and the flirter isn't taken (unless an Adulterer). The flirter's own romantic value is between −20 (given up after rejections) and 50 (dates take over). Then a roll: d1 + their romantic value / 1000 (+0.1 if Seductive) over 0.5. The other's side (their sexuality, being taken, the age gap) is found out only when the flirt ends. A flirt replaces that tick's chat or shop talk.
- **Memory limit:** at a total potency of 2000, a new topic gets in only if it starts at **100 or more**.
- **Subject reference: snapshots plus categories.** A subject is a snapshot of a specific object (a building, environment object or Utopian: its kind, id, name, where it was seen and when), a kind of item (items have no individual identity, so the item's name identifies it), or a general category (`TopicCategory`, such as Work). It never holds the live object, so a demolished building or felled tree leaves a stale but valid topic.
- **Two Utopians recognise the same subject.** A subject's identity is its kind plus the object's id (or the item's name, or the category). The name, place and tick are only what that Utopian remembers. Two Utopians' snapshots of Park #12 are the same subject, so if one loves Park #12 and the other hates it, they disagree. Park #12 and Park #13 are different subjects.

## 6. Implementation

Package `game.engine.colonist.topics`.

| Class | Role |
|---|---|
| `Subject` | A `Ref` (the mind's shared key, `engine.colonist.mind`) plus what the Utopian remembers of it; equality is the Ref's. |
| `TopicCategory` | General subjects, each with privacy, pleasantness and starting opinion. Only `WORK` so far. |
| `Topic` | The fields above. Potency falls 1 every `DECAY_INTERVAL` (10) ticks; it is stored with the tick it was set and worked out on demand (`potencyAt`), so nothing ticks every topic every tick. Reigniting keeps the ticks already counted towards the next −1. Being brought up stalls decay for `STALL_TICKS` (60). Synchronized. |
| `TopicMemory` | Topics in a `HashMap` by `Ref`, plus an active map of topics with potency above 0, pruned by a queue of expiry ticks. Choosing a topic only looks at the active ones, never at everything the Utopian ever had an opinion on. Enforces the 2000 limit. |
| `TopicDefaults` | Privacy, pleasantness and starting opinion of a new topic by subject, with the owner's personal leaning. |
| `TopicExchange` | `choose` (what the speaker brings up), `discuss` (what it does, arguments included) and `mostDisagreed`. |
| `experience.Experience` | Sealed root of what can happen to a Utopian that gives a topic or changes an opinion. Each kind has its own sealed interface in the `experience` package, holding its records: `FoodExperience` (`Ate`), `VenueExperience` (`Arrived`, `Visited`, `OrderOutcome`), `WorkExperience` (`StartedWork`, `WorkedHour`) and `WorldExperience` (`Saw`, `Bought`, `Felled`). |
| `experience.OpinionShaper` | `react(experience, ...)`: the one place an experience becomes a topic and an opinion change, with one branch per kind. A new kind is a new interface, a `permits` entry on `Experience` and a branch here; the compiler points out any switch that misses it. |

- **Where they live.** Generic topics are on `Colonist.getTopics()`, also reached as `ColonistMemory.getTopics()`: interactions only hold the two `Colonist`s. Relationship topics and the set of discussed subjects are on `Relationship`.
- **One function for experiences.** Every way a Utopian gets a topic or changes their mind from what they do goes through `ActionManager.experience(Experience)`. It is fired on the Utopian's own bus (safe from any thread, e.g. Payroll's), drained at the start of their next tick: the `Mind` subscribes topics through `OpinionShaper.react` and the desire wake-ups, and noticers subscribe to the records they care about (see `EVENT_SYSTEM.md` and `CRAFTING_SYSTEM.md`). `OpinionShaper.react` which creates or reignites the topic with the right source and moves the opinion:

    | Experience | Raised by | Topic | Opinion change |
    |---|---|---|---|
    | `FoodExperience.Ate(food)` | `ConsumeAction` | the food (doing) | taste reaction / 10 |
    | `VenueExperience.Arrived(venue)` | `RecreationAction`, on arrival | the venue (doing) | none |
    | `VenueExperience.Visited(venue, averageCrowd)` | `RecreationAction`, on leaving | the venue (doing) | ±5 from extroversion and the crowd |
    | `VenueExperience.OrderOutcome(venue, served)` | `OrderFoodAction`, when it ends | the cafe (doing) | served +2, not served −5 |
    | `WorkExperience.StartedWork` | `ActionManager` | Work (doing) | none |
    | `WorkExperience.WorkedHour(paid)` | Payroll, through `Colonist.experience` | Work (doing) | paid +1, unpaid −2 |
    | `WorldExperience.Saw(building)` | the remembered-building listener | the building (seeing) | none |
    | `WorldExperience.Bought(item)` | `ShopAction` | the item (doing) | none |
    | `WorldExperience.Felled(tree)` | `ChopAction` | that tree (doing) | none |

  Hearing: being told about a topic in a conversation. Seeing a building again does not reignite its topic (that would fire every tick it stays in view).
- **Starting opinions.** A new topic's opinion is the subject's base (`TopicDefaults.baseOpinion`) plus the owner's **leaning**: a stable pseudo-random −25..25 from their id and the subject's `Ref` (`Ref.stableHash`), so Utopians don't all start alike, and the same Utopian always leans the same way on the same thing. `TopicMemory` knows its owner's id (`new TopicMemory(ownerId)`; −1 for nobody, no leaning). Food and features start at 0.
- **Taste and flavours.** Every food has five flavours, 0..100 (`Flavour`, `FlavourProfile`, the `Flavoured` interface on the four foods): sweetness, savouriness, spiciness, sourness and bitterness. Every Utopian has a `ColonistTaste` in their `Mind` (`taste()`/`setTaste`): how much they like each flavour, −100..100. Starting colonists get a random taste; lab-grown ones get the taste set on the Utopilab's sliders (free, no points). A meal's reaction is Σ(flavour × like) / Σ flavour (−100..100), and each meal moves the food's opinion by reaction / 10, so two Utopians on the same diet drift apart if their tastes differ.
- **Park and cafe visits.** While at the venue, `RecreationAction` counts the other awake Utopians on the tiles around (what the social check sees) each tick and averages it. On leaving: crowd = min(average, 4) / 4 and preferred = (EXTROVERSION + 100) / 200; the opinion moves by 5 × (1 − 2 × |crowd − preferred|). A packed park pleases extroverts and puts introverts off, and the reverse for an empty one. A visit cut short by a higher-priority action (rather than ended) is not judged.
- **Choosing.** Candidates are the speaker's active generic topics plus the relationship's, keeping those whose privacy is at most the pair's closeness (`Relationship.closeness()`, floored at 0, so privacy 0 or below is shared with anyone), weighted by potency. Subjects not yet discussed in the relationship come first; discussed ones only when nothing else is left.
- **Discussing.** `ChitChatAction` and `CoworkerInteract` pick a topic when claimed (`InteractAction.usesTopics()`) and discuss it when they end, after their own platonic change. The speaker's topic stalls (no decay for `Topic.STALL_TICKS`). If the listener knows the subject, their topic is reignited (hearing) and stalled too, and 10% of the gap between the two opinions comes off both sides' platonic value. Opinions within 10 of each other also give both +1 (`AGREEMENT_BONUS`, `AGREE_WITHIN`): bonding over a shared view. If not, they get a new heard topic (their own starting opinion, as above; food 0 as they haven't tasted it; the speaker's pleasantness), with no penalty.
- **Opinions rub off** (`TopicExchange.pull`). After a discussion that didn't turn into an argument, the listener's opinion moves toward the speaker's by a share of the gap. A newly heard topic starts from the listener's own view moved the same way.
    - Liking: up to 2% of the gap (`LIKING_PULL`), in proportion to the listener's platonic value for the speaker; none if 0 or below.
    - Newcomers: another 10% (`NEWCOMER_PULL`) while the listener hasn't settled in (likes nobody at 30 or more) and the speaker has. A Utopian arriving in an established colony takes on its views until they've made a friend. At the colony's start nobody is settled, so the founders keep their own views.
    - Why: veterans' opinions converge through shared experience (in a 14-day run, everyone's opinion of the Park reached 100), and a newcomer who started at the default paid for the gap in every chat. A Utopian arriving on day 11 ended up negative with nearly everyone; with the pull they end up mildly positive.
    - Measured (four 14-day runs): median platonic on day 14 of 71–98, with arguments and a few enemies, against roughly 54–77 before. A wider agreement band, or letting small gaps cost nothing, brought back the rush to best friends (median 100, no arguments). Both relationships then record the subject as discussed, as a relationship topic with the conversation's doing potency. The timeline text gains "about <topic>".
- **Arguments.** When both knew the topic and their opinions are at least `ARGUMENT_GAP` (80) apart, the exchange may turn into an argument: chance (gap − 80) / 120, times 1 − (average PATIENCE) / 200 (0.5 for a patient pair, 1.5 for an impatient one), times up to 1.5 for the angrier one's anger, capped at 1. An argument costs both another 5 platonic, and each digs in: their opinion moves 3 further toward their own side. The timeline reads "argued with B about X".
- **Enemies keep clashing.** `ArgueAction`: when the social check finds someone the Utopian's platonic value for is at or below −20 (up to 0 when furious, see `MOOD_SYSTEM.md`), they may argue instead of chatting (from 50%, up with dislike and impatience, down with patience, 5–95%). It is about the topic the two disagree on most (`TopicExchange.mostDisagreed`), costs −1 platonic a tick each and drains 2 social battery a tick, then the topic is discussed as usual (and can escalate).
- **Relationship values** are clamped to −100..100, and "Nemisis" (−80) is now reachable (it was checked after −50). The platonic label follows the value back: between −50 and 50 it clears, and the timeline reads "no longer sees B as Enemies".
- **Placeholders** (`TODO author`) are marked in code: the flavour profiles of the four foods; the leaning (±25); every number in `OpinionShaper` (taste divisor 10, visit swing 5, packed crowd 4, served +2, unserved −5, paid +1, unpaid −2); the argument gap, loss and dig-in; `ArgueAction`'s threshold, odds, length and drain; the stall length (60 ticks); privacy everywhere 0; items, food and trees have pleasantness and opinion 0; pleasantness and opinion 0 except recreation buildings (the Park example, 80 and 60, which Cafes share since they are both `BuildingType.RECREATION`); the listener's opinion of a newly heard topic doesn't take after the speaker's.

## 7. Open points (author to decide)

- Other interactions that use relationship-specific topics, and what creates relationship-specific topics besides conversations (for example, noticing something about the other Utopian).
- Whether personality (not just the leaning) should shape starting opinions. (Opinions rubbing off is decided: see "Opinions rub off".)
- Which other experiences should move opinions (work conditions, a home's furniture, a tree's wood), and whether conversations can make up after an argument.
- What, if anything, pleasantness does in an exchange.
- Events for destroyed objects (a demolished building, a felled tree) that give or reignite topics.
