# Moods

How a Utopian feels, why, and what it changes. Package `game.engine.colonist.mood`. Every number is a placeholder (`TODO author` in the code).

## The model

- **Moodlet**: one reason for feeling something ("Wasn't paid", about Work). It has a cause (`Subject`, so a `Ref`), a `MoodletKind`, and points for one or more emotions. It fades evenly to nothing over the kind's duration.
- **Emotion**: JOY, SADNESS, ANGER, FEAR, DISGUST, each 0..100: the sum of what the moodlets give it.
- **Overall mood**: 50 + joy/2 − (strongest bad emotion + half the others)/2, clamped to 0..100. 50 is neutral.
- **The word for them** ("Angry"): the strongest emotion at 20 or more, else "Content".

The same cause and kind again **tops up** what is left, up to the kind's cap, and starts the fade afresh. Ten unpaid hours are one strong moodlet.

`MoodletKind` is the table to balance: text, hours, cap, and points per emotion.

## Where it lives

`Colonist.getMood()`, also `Mind.mood()`: on the `Colonist` because interactions only hold the two `Colonist`s. `Mind.about(ref).moodlets()` gives what one thing makes them feel, and `Mood.mainCause(emotion)` what is most behind an emotion.

Only the Utopian's own thread changes their mood. `level`, `overall` and `dominant` read an immutable snapshot, so any thread can call them. It is recounted when a moodlet is added and every 10 ticks.

## From experience to moodlet

1. Something happens and an `Experience` is raised, with `ActionManager.experience` or, for code that only holds the Colonist (payroll, effects, interactions, homes), `Colonist.experience`.
2. On their next tick `MoodShaper.react` picks the moodlet. It runs after `OpinionShaper`, so it sees the updated opinion (food goes by opinion: under 15 either way leaves nothing).
3. `MoodShaper.scale` fits it to the Utopian, always within x0.25 to x2:

| Emotion | Scaled by |
|---|---|
| Joy | from a person: EXTROVERSION (x0.5..1.5) and how close they are (up to x1.5) |
| Sadness | SENSITIVITY (x0.5..1.5); more from someone close (up to x2), less from someone disliked (down to x0.5) |
| Fear | SENSITIVITY |
| Anger | less with PATIENCE (x1.5..0.5); from a person also SENSITIVITY, and dislike (up to x2) |
| Disgust | dislike (up to x1.5) |

What leaves one:

| Kind | Moodlets |
|---|---|
| Food, venues | liked or disliked food, a good or bad visit (crowd against EXTROVERSION), served or not |
| Work, money | paid, unpaid, quitting, buying something |
| Body | hungry, starving (hourly while it lasts), collapsing, 4+ hours' sleep at home, loneliness |
| Home | moving in, losing it (moving straight to another isn't losing one) |
| People | chats, arguments, jokes, flirts; becoming lovers, breaking up, a new best friend or nemesis |

**Loneliness:** 24 hours without a conversation, 6 minutes sooner per point of EXTROVERSION (later for introverts), then every 6 hours. Ordering and buying don't count as company.

## What mood changes

| System | Effect |
|---|---|
| Jokes | +1% wish to joke per 5 joy (cap 60% as before). The listener's joy/5 helps it land; their (anger + disgust)/4 makes offence likelier |
| Arguments | They argue with anyone at −20 + anger/5 or below, anger/4 % more often. Disagreements escalate up to x1.5 more, by the angrier of the two |
| Flirting | Sadness and fear lower the wish (0.0025 a point) |
| Chats | Keep-going roll + (joy − sadness)/10: longer chats, more platonic |
| Food (`FoodPreference`) | They eat what they fancy most of what they carry; a restaurant order is the most filling, plus half its score. Disgust multiplies dislikes (up to x3). Below −100 they refuse it, **never when FAMISHED** |
| Leisure | Each point under neutral makes recreation win over a desire as a point of social battery does |
| Work (`Colonist.workUnits`) | Up to 20% of ticks wasted when miserable, up to 10% counting double when happy. Building, crafting, chopping and mining; farming, bar and trading steps are single events, so unchanged |

To make something else depend on mood, read the emotion it is about: `colonist.getMood().level(Emotion.DISGUST)`.

## Extreme emotions

`ExtremeEmotionDrive` (after sleep, before work): an emotion at 80 or more for 3 hours gets the better of them. It asks every `EmotionReaction` to that emotion how well it **fits** this Utopian now (personality, quirks, relationships, what is behind the emotion, who is around) and picks one with chance in proportion. Then no more for a day.

While a reaction runs they start no work, leisure or conversations. Food and sleep still win, and the reaction resumes afterwards. Work and errands that can't be put down are finished first.

To add one: implement `EmotionReaction` (`emotion`, `fit`, `start`, `describe`) and add it to `ReactionRegistry`.

| Reaction | To | Fit |
|---|---|---|
| Withdraw (`WithdrawReaction`) | sadness | 60 − EXTROVERSION/2. 0 without a home, or when hunger is the main cause. Goes home for up to 6 hours, or until sadness is under 50 |

### To design (author)

- **Confide in a close friend** (sadness): for the extroverted with a close enough friend. Utopians don't remember where other people are, so seeking one out needs that first.
- Reactions to extreme anger (an outburst), fear and disgust.
- Mood for death, marriage and birth, once those happen in the game: add a record, a branch in `MoodShaper` and a `MoodletKind`.
- Whether Utopians talk about what is on their mind: HUNGER, REST, HOME and COMPANY are `TopicCategory`s only so moodlets have a `Ref`; nothing makes topics of them.

## Measured (14 days, headless world, 8 Utopians)

With food and credits supplied daily:

| | Before moods (6 runs) | With moods (6 runs) |
|---|---|---|
| Median platonic | 50–70 | 40–62 |
| Arguments | 0–30 | 3–23 |
| Overall mood, median by day (2 runs) | – | 52–60 |
| Withdrawals | – | 0 in the 4 runs with reactions |

Platonic values come out a little lower than before. One Utopian starves in these runs, with or without moods, and sits at 0.

Left unsupplied, that world runs out of food and wages after about three days, and overall mood falls to 0 for most. Withdrawing doesn't trigger there, since hunger is the cause.
