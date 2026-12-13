# Advanced socialising: Topics

Design intent from the author. Follow it as written. Anything not stated is under "Open points" for the author to decide. Do not invent behaviour for those. This extends `SOCIAL_SYSTEM.md` (social battery, extroversion, interactions) and the existing interaction actions (`ChitChatAction`, `FlirtAction`, `DateAction` and others). Read `COLONIST_ACTIONS.md` for the action model. Colonists are called Utopians in game.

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
- Starts at a **fixed value by how the Utopian got the topic**: **50 for doing** something, **10 for seeing** it, **5 for hearing** about it. (The Park example above is a fixed 30 at first.) Some events, such as marriage, can give extremely high starting potency.
- **Decreases by 1 every tick.**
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
| Potency | Fixed at 30 at first |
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
- The social battery from `SOCIAL_SYSTEM.md` still limits who a Utopian can interact with.

## 5. Open points (author to decide)

- Flirting: what decides success is already in the code. Other interactions that use relationship-specific topics are a later issue.
- At the 2000 total, how high must a new topic's starting potency be to be added (a threshold, or compared with the existing topics)?
- **How is a subject referenced, given that objects can be destroyed or changed (a felled tree, a demolished building)? The author is still working this out.**
