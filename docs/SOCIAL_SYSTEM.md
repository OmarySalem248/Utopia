# Social interactions: jokes, gossip and quirks

What a Utopian starts with someone nearby, and the personality that shapes it. How the social drive finds people is in `COLONIST_ACTIONS.md` ("Social" and "Reach"). Topics, chats and arguments are in `TOPICS_SYSTEM.md`. Every number below is a placeholder (`TODO author` in the code).

## Choosing an interaction

`InteractionChooser` tries each choice in order and starts the first one that wants to happen:

1. Flirt (`FlirtAction`)
2. Argue (`ArgueAction`)
3. Gossip (`GossipAction`)
4. Joke (`JokeAction`)
5. Shop talk (`CoworkerInteract`), when both are in their shared workplace
6. Chat (`ChitChatAction`)

A choice is a function of the `Situation` that returns the interaction, or null if it doesn't want to happen. `Situation` holds:
- the pair;
- whether they are coworkers at work;
- who is in the initiator's reach (`present`);
- a random generator.

## Personality

Seven traits, each −100..100: FRIENDLINESS, HUMOUR, INFLUENCE, ROMANCE, SENSITIVITY (how easily they take offence), EXTROVERSION (social battery) and PATIENCE.

**Quirks** (`personality.Quirk`, seven so far) are yes-or-no traits held in `Personality` (`has(Quirk)`, `getQuirks()`).
- A Utopian designed in the Utopilab picks exactly 3 (`UtopianDesign.QUIRKS`), free of charge. The panel refuses a fourth tick and won't Create until three are ticked.
- Random colonists get 3 at random. The starting presets get fitting ones in `PersonalityFactory`.

| Quirk | Effect |
|---|---|
| Tasteless | Half their jokes are crude. Crude jokes never offend them. |
| Seductive | +0.1 to the wish to flirt, +10 to the flirt roll. |
| Gossiper | Gossips 40% of the time instead of 15%, about feelings of 10 or more instead of 20. |
| Egomaniac | None yet. |
| Workaholic | None yet. |
| Nerd | None yet. |
| Adulterer | Flirts while taken, and is open to flirts while taken. Nothing else gets past being taken. |

## Jokes (`JokeAction`)

- Lasts at most 3 ticks; cooldown 180; 1 battery a tick.
- The teller wants to joke with chance 15 + HUMOUR/5 + joy/5 %, capped at 60%.
- A Tasteless teller's joke is crude half the time.

How it goes (`JokeAction.react`, two d100 rolls; the listener's mood adds joy/5 to the landing roll and (anger + disgust)/4 to the offence roll, see `MOOD_SYSTEM.md`):

| Outcome | When | Effect |
|---|---|---|
| Offended | crude, listener not Tasteless, and listener SENSITIVITY − listener HUMOUR/2 − teller HUMOUR/4 + d100 − 50 > 0 | listener −5 platonic toward the teller |
| Landed | d100 + teller HUMOUR/2 + listener HUMOUR/4 ≥ 60 | both +3 (+5 for a crude joke) |
| Flopped | otherwise | listener −1 |

A funny teller gets away with crude jokes: with a neutral listener, a teller at HUMOUR 0 offends half the time and one at 100 a quarter of the time. Their humour also makes the joke land.

## Gossip (`GossipAction`)

U1 talks to U2 about U3, who isn't there.

**Who is talked about.** U3 is the Utopian U1 feels most strongly about (|platonic| ≥ 20, or 10 for a Gossiper), who is not U2 and not in U1's reach.
- U1 gossips with chance 15% (40% for a Gossiper).
- The gossip is positive if U1 likes U3 (platonic > 0), negative otherwise.
- U1 can't know what U2 thinks of U3. If U2 has never met U3, the gossip forms U2's first impression.

**Length:** at most 4 ticks; cooldown 180; 1 battery a tick.

**What U2 makes of it** (`GossipAction.react`): changes to U2's platonic toward U1 and toward U3.
- "Likes" means 0 or above.
- A bit = 3, a lot = 10.
- Nemesis is −80 or below (`Relationship.NEMESIS`).

Positive gossip (nice things about U3):

| U2 → U1 | U2 likes U3 | U2 dislikes U3 |
|---|---|---|
| likes | both a bit more | above Nemesis: U3 a bit more. Nemesis: no change of mind, U1 a bit less |
| dislikes | U1 a bit more | whichever is disliked least is disliked a bit more (tie: U1) |

Negative gossip (bad things about U3):

| U2 → U1 | U2 likes U3 | U2 dislikes U3 |
|---|---|---|
| likes | whichever is liked least is liked a bit less (tie: U3, trusting U1) | U1 a bit more, U3 a bit less |
| dislikes | U1 a lot less | whichever is disliked most is disliked a bit more (tie: U1) |

**Text.** The timeline reads "said nice things about C to B" or "badmouthed C to B".

## Measured (14 days, headless world, 8 Utopians, 2 runs)

| | Run 1 | Run 2 |
|---|---|---|
| Positive gossip | 127 | 115 |
| Negative gossip | 0 | 3 |
| Jokes landed | 62 | 65 |
| Jokes flopped | 37 | 40 |
| Crude jokes: landed / flopped / offended | 13 / 3 / 8 | 5 / 4 / 7 |

Gossip is mostly positive because most relationships in that world are positive.
