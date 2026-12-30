package game.engine.actions.interactions;

import game.engine.colonist.mood.Mood;
import game.engine.colonist.mood.Emotion;
import game.engine.colonist.topics.Subject;
import game.engine.colonist.topics.experience.SocialExperience;
import game.engine.colonist.Colonist;
import game.engine.colonist.personality.Personality;
import game.engine.colonist.personality.PersonalityTraits;
import game.engine.colonist.personality.Quirk;
import game.engine.relationships.RelationshipType;

import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;

/**
 * Colonist 1 tells colonist 2 a joke. A {@link Quirk#TASTELESS} teller's joke may be crude. How it goes
 * ({@link #react}):
 * <ul>
 *   <li>A crude joke can offend: the listener's sensitivity against their own humour and the teller's. A funny enough
 *       teller gets away with it; a Tasteless listener is never offended.</li>
 *   <li>Otherwise it lands or flops: d100 plus the teller's humour and some of the listener's.</li>
 * </ul>
 * TODO author: every number here is a placeholder.
 */
public class JokeAction extends InteractAction {

    public static final int COOLDOWN = 180;
    /** Chance in 100 that a Tasteless teller's joke is crude. */
    static final int CRUDE_CHANCE = 50;
    /** Joke quality at which it lands. */
    static final int LANDS_AT = 60;
    static final int LANDED_GAIN = 3;
    static final int CRUDE_LANDED_GAIN = 5;
    static final int FLOP_LOSS = 1;
    static final int OFFENCE_LOSS = 5;

    public enum Outcome { LANDED, FLOPPED, OFFENDED }

    private final boolean crude;
    private Outcome outcome;

    public JokeAction(Colonist c1, Colonist c2) {
        this(c1, c2, ThreadLocalRandom.current());
    }

    JokeAction(Colonist c1, Colonist c2, RandomGenerator rng) {
        super(c1, c2, 3);
        crude = c1.getPersonality().has(Quirk.TASTELESS) && rng.nextInt(100) < CRUDE_CHANCE;
    }

    /** Whether {@code teller} feels like telling a joke: 15% plus a fifth of their humour and of their joy, at most 60%. */
    public static boolean wantsToJoke(Colonist teller, RandomGenerator rng) {
        int humour = teller.getPersonality().getTrait(PersonalityTraits.HUMOUR);
        return rng.nextInt(100) < Math.clamp(15 + humour / 5 + teller.getMood().level(Emotion.JOY) / 5, 0, 60);
    }

    /**
     * How a joke goes, from two d100 rolls (1..100).
     * Offended (crude only, listener not Tasteless): listener SENSITIVITY − listener HUMOUR/2 − teller HUMOUR/4
     * + offenceRoll − 50 > 0. Else landed: qualityRoll + teller HUMOUR/2 + listener HUMOUR/4 ≥ {@link #LANDS_AT}.
     */
    static Outcome react(Personality teller, Personality listener, boolean crude, int qualityRoll, int offenceRoll) {
        int tellerHumour = teller.getTrait(PersonalityTraits.HUMOUR);
        int listenerHumour = listener.getTrait(PersonalityTraits.HUMOUR);
        if (crude && !listener.has(Quirk.TASTELESS)) {
            int offence = listener.getTrait(PersonalityTraits.SENSITIVITY) - listenerHumour / 2 - tellerHumour / 4
                    + offenceRoll - 50;
            if (offence > 0) return Outcome.OFFENDED;
        }
        int quality = qualityRoll + tellerHumour / 2 + listenerHumour / 4;
        return quality >= LANDS_AT ? Outcome.LANDED : Outcome.FLOPPED;
    }

    public boolean isCrude() { return crude; }
    public Outcome getOutcome() { return outcome; }

    @Override public int baseCooldown() { return COOLDOWN; }
    @Override protected int batteryCostPerTick() { return 1; }
    @Override protected void onTick() {}

    @Override
    protected void onComplete() {
        RandomGenerator rng = ThreadLocalRandom.current();
        // The listener's mood tips both rolls: joy helps it land, anger and disgust make them quick to take offence
        Mood mood = c2.getMood();
        int quality = rng.nextInt(1, 101) + mood.level(Emotion.JOY) / 5;
        int offence = rng.nextInt(1, 101) + (mood.level(Emotion.ANGER) + mood.level(Emotion.DISGUST)) / 4;
        outcome = react(c1.getPersonality(), c2.getPersonality(), crude, quality, offence);
        switch (outcome) {
            case LANDED -> {
                int gain = crude ? CRUDE_LANDED_GAIN : LANDED_GAIN;
                rel1.adjustValue(RelationshipType.PLATONIC, gain);
                rel2.adjustValue(RelationshipType.PLATONIC, gain);
                c1.setStatus(c2.getName() + " laughed at my joke");
                c2.setStatus(c1.getName() + " is hilarious");
            }
            case FLOPPED -> {
                rel2.adjustValue(RelationshipType.PLATONIC, -FLOP_LOSS);
                c1.setStatus("My joke fell flat with " + c2.getName());
                c2.setStatus(c1.getName() + " told a terrible joke");
            }
            case OFFENDED -> {
                rel2.adjustValue(RelationshipType.PLATONIC, -OFFENCE_LOSS);
                c1.setStatus(c2.getName() + " can't take a joke");
                c2.setStatus("Offended by " + c1.getName() + "'s joke");
            }
        }
    }

    @Override
    public String timelineText() {
        String joke = crude ? "a crude joke" : "a joke";
        if (outcome == null) return "told " + c2.getName() + " " + joke;
        return "told " + c2.getName() + " " + joke + switch (outcome) {
            case LANDED -> " (it landed)";
            case FLOPPED -> " (it flopped)";
            case OFFENDED -> " (" + c2.getName() + " was offended)";
        };
    }

    @Override
    protected void raiseExperiences(Subject first, Subject second) {
        c1.experience(new SocialExperience.Joked(second, switch (outcome) {
            case LANDED -> SocialExperience.Joke.GOT_A_LAUGH;
            case FLOPPED -> SocialExperience.Joke.FELL_FLAT;
            case OFFENDED -> SocialExperience.Joke.CAUSED_OFFENCE;
        }));
        c2.experience(new SocialExperience.Joked(first, switch (outcome) {
            case LANDED -> SocialExperience.Joke.LAUGHED;
            case FLOPPED -> SocialExperience.Joke.UNAMUSED;
            case OFFENDED -> SocialExperience.Joke.OFFENDED;
        }));
    }
}
