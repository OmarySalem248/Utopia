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
    - Success is the original roll, unchanged: d100 + both romantic values + the flirter's romance / 10; over 90 lands, 80 to 90 comes across as creepy. No opinion gap applies. (The original added the success platonic +1 to the flirter's side twice; it now goes to each side once.)
    - Afterwards the feature is stalled in the flirter's mind and recorded as discussed in both relationships.
    - Who flirts: mutually attracted, unrelated adults (both over 18) with the original age-gap rules, neither taken, the flirter's romantic value under 50, and the original roll (d1 + both romantic values / 2000 over 0.5). A flirt replaces that tick's chat or shop talk.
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
| `TopicDefaults` | Privacy, pleasantness and starting opinion of a new topic by subject. |
| `TopicExchange` | `choose` (what the speaker brings up) and `discuss` (what it does). |

- **Where they live.** Generic topics are on `Colonist.getTopics()`, also reached as `ColonistMemory.getTopics()`: interactions only hold the two `Colonist`s. Relationship topics and the set of discussed subjects are on `Relationship`.
- **Sources so far.** Doing: arriving at a recreation venue (`RecreationAction`, the specific venue), starting work (`ActionManager`, the Work category), eating something (`ConsumeAction`, the food), buying something (`BuyInteraction`, the item) and felling a tree (`ChopAction`, that tree). Seeing: a building newly remembered (`MemoryMap`'s remembered-building listener now passes the snapshot). Hearing: being told about a topic in a conversation. Seeing a building again does not reignite its topic (that would fire every tick it stays in view).
- **Choosing.** Candidates are the speaker's active generic topics plus the relationship's, keeping those whose privacy is at most the pair's closeness (`Relationship.closeness()`, floored at 0, so privacy 0 or below is shared with anyone), weighted by potency. Subjects not yet discussed in the relationship come first; discussed ones only when nothing else is left.
- **Discussing.** `ChitChatAction` and `CoworkerInteract` pick a topic when claimed (`InteractAction.usesTopics()`) and discuss it when they end, after their own platonic change. The speaker's topic stalls (no decay for `Topic.STALL_TICKS`). If the listener knows the subject, their topic is reignited (hearing) and stalled too, and 10% of the gap between the two opinions comes off both sides' platonic value. If not, they get a new heard topic (opinion 0, the speaker's pleasantness). Both relationships then record the subject as discussed, as a relationship topic with the conversation's doing potency. The timeline text gains "about <topic>".
- **Placeholders** (`TODO author`) are marked in code: the stall length (60 ticks); privacy everywhere 0; items, food and trees have pleasantness and opinion 0; pleasantness and opinion 0 except recreation buildings (the Park example, 80 and 60, which Cafes share since they are both `BuildingType.RECREATION`); a newly heard topic's opinion is 0.

## 7. Open points (author to decide)

- Other interactions that use relationship-specific topics, and what creates relationship-specific topics besides conversations (for example, noticing something about the other Utopian).
- Whether the speaker's opinion should rub off on a listener who hears about something new, and how personality shapes starting opinions.
- What, if anything, pleasantness does in an exchange.
- Events for destroyed objects (a demolished building, a felled tree) that give or reignite topics.
