package game.engine.colonist.personality;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public class Personality {
    private boolean mono;
    private Map<PersonalityTraits, Integer> personality;
    /** Yes-or-no traits; see {@link Quirk}. Fixed once the Utopian exists, so not synchronized. */
    private final EnumSet<Quirk> quirks = EnumSet.noneOf(Quirk.class);

    // Default: initialize all traits to 0
    public Personality() {
        personality = new EnumMap<>(PersonalityTraits.class);
        for (PersonalityTraits ptrait : PersonalityTraits.values()) {
            personality.put(ptrait, 0);
        }
        this.mono =true;
    }

    public Personality(Map<PersonalityTraits, Integer> traits) {
        personality = new EnumMap<>(PersonalityTraits.class);
        for (PersonalityTraits ptrait : PersonalityTraits.values()) {
            personality.put(ptrait, traits.getOrDefault(ptrait, 0));
        }
        this.mono = true;
    }
    public Personality(Map<PersonalityTraits, Integer> traits,boolean mono) {
        personality = new EnumMap<>(PersonalityTraits.class);
        for (PersonalityTraits ptrait : PersonalityTraits.values()) {
            personality.put(ptrait, traits.getOrDefault(ptrait, 0));
        }
        this.mono = mono;
    }

    public int getTrait(PersonalityTraits trait) {
        return personality.get(trait);
    }
    public boolean getMono(){return mono;}

    public void modTrait(PersonalityTraits trait, int change) {
        personality.put(trait, personality.get(trait) + change);
    }

    public Map<PersonalityTraits, Integer> getAllTraits() {
        return personality;
    }

    /** Adds these quirks; for building a personality, before the Utopian exists. */
    public Personality withQuirks(Set<Quirk> more) {
        quirks.addAll(more);
        return this;
    }

    public Personality withQuirks(Quirk... more) {
        return withQuirks(Set.of(more));
    }

    public boolean has(Quirk quirk) { return quirks.contains(quirk); }

    public Set<Quirk> getQuirks() { return Collections.unmodifiableSet(quirks); }
}

