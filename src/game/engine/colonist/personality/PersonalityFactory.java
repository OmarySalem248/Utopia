package game.engine.colonist.personality;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.Random;

public class PersonalityFactory {
    public static Personality funGuy() {
        Map<PersonalityTraits, Integer> traits = new EnumMap<>(PersonalityTraits.class);
        traits.put(PersonalityTraits.FRIENDLINESS, 70);
        traits.put(PersonalityTraits.HUMOUR, 50);
        // traits.put(PersonalityTraits.EXTROVERSION, ); // TODO author: set by hand (unset = 0)
        traits.put(PersonalityTraits.PATIENCE, 30); // TODO author: dummy value, set by hand
        return new Personality(traits).withQuirks(Quirk.TASTELESS);
    }
    public static Personality player() {
        Map<PersonalityTraits, Integer> traits = new EnumMap<>(PersonalityTraits.class);
        traits.put(PersonalityTraits.ROMANCE, 70);
        traits.put(PersonalityTraits.SENSITIVITY, 0); // TODO author: placeholder
        return new Personality(traits,false).withQuirks(Quirk.SEDUCTIVE);
    }
    public static Personality futureDictator() {
        Map<PersonalityTraits, Integer> traits = new EnumMap<>(PersonalityTraits.class);
        traits.put(PersonalityTraits.INFLUENCE, 70);
        traits.put(PersonalityTraits.HUMOUR, 50);
        traits.put(PersonalityTraits.FRIENDLINESS, -30);
        // traits.put(PersonalityTraits.EXTROVERSION, ); // TODO author: set by hand (unset = 0)
        traits.put(PersonalityTraits.PATIENCE, -40); // TODO author: dummy value, set by hand
        return new Personality(traits).withQuirks(Quirk.EGOMANIAC, Quirk.WORKAHOLIC);
    }
    public static Personality futureHaremOwner(){
        Map<PersonalityTraits, Integer> traits = new EnumMap<>(PersonalityTraits.class);
        traits.put(PersonalityTraits.INFLUENCE, 70);
        traits.put(PersonalityTraits.HUMOUR, -20);
        traits.put(PersonalityTraits.FRIENDLINESS, -30);
        traits.put(PersonalityTraits.ROMANCE, 20);
        traits.put(PersonalityTraits.SENSITIVITY, -40); // TODO author: placeholder
        return new Personality(traits,false).withQuirks(Quirk.SEDUCTIVE, Quirk.EGOMANIAC);
    }
    public static Personality comedian(){
        Map<PersonalityTraits, Integer> traits = new EnumMap<>(PersonalityTraits.class);
        traits.put(PersonalityTraits.INFLUENCE, 0);
        traits.put(PersonalityTraits.HUMOUR, 50);
        traits.put(PersonalityTraits.FRIENDLINESS, 20);
        traits.put(PersonalityTraits.ROMANCE, 20);
        traits.put(PersonalityTraits.SENSITIVITY, -20); // TODO author: placeholder
        traits.put(PersonalityTraits.PATIENCE, 10); // TODO author: dummy value, set by hand
        return new Personality(traits).withQuirks(Quirk.TASTELESS);
    }
    public static Personality awkwardDude(){
        Map<PersonalityTraits, Integer> traits = new EnumMap<>(PersonalityTraits.class);
        traits.put(PersonalityTraits.INFLUENCE, 20);
        traits.put(PersonalityTraits.HUMOUR, 50);
        traits.put(PersonalityTraits.FRIENDLINESS, 20);
        traits.put(PersonalityTraits.ROMANCE, 10);
        traits.put(PersonalityTraits.SENSITIVITY, 60); // TODO author: placeholder
        traits.put(PersonalityTraits.PATIENCE, 20); // TODO author: dummy value, set by hand
        return new Personality(traits).withQuirks(Quirk.NERD);
    }
    public static Personality caring(){
        Map<PersonalityTraits, Integer> traits = new EnumMap<>(PersonalityTraits.class);
        traits.put(PersonalityTraits.INFLUENCE, 50);
        traits.put(PersonalityTraits.HUMOUR, 30);
        traits.put(PersonalityTraits.FRIENDLINESS, 90);
        traits.put(PersonalityTraits.ROMANCE, 50);
        traits.put(PersonalityTraits.SENSITIVITY, 50); // TODO author: placeholder
        traits.put(PersonalityTraits.PATIENCE, 60); // TODO author: dummy value, set by hand
        return new Personality(traits).withQuirks(Quirk.GOSSIPER);
    }
    public static Personality perfectionist(){
        Map<PersonalityTraits, Integer> traits = new EnumMap<>(PersonalityTraits.class);
        traits.put(PersonalityTraits.INFLUENCE, 40);
        traits.put(PersonalityTraits.HUMOUR, 0);
        traits.put(PersonalityTraits.FRIENDLINESS, -20);
        traits.put(PersonalityTraits.ROMANCE, 30);
        traits.put(PersonalityTraits.SENSITIVITY, 40); // TODO author: placeholder
        // traits.put(PersonalityTraits.EXTROVERSION, ); // TODO author: set by hand (unset = 0)
        traits.put(PersonalityTraits.PATIENCE, -20); // TODO author: dummy value, set by hand
        return new Personality(traits).withQuirks(Quirk.WORKAHOLIC, Quirk.NERD);
    }
    public static Personality turd(){
        Map<PersonalityTraits, Integer> traits = new EnumMap<>(PersonalityTraits.class);
        traits.put(PersonalityTraits.INFLUENCE, 20);
        traits.put(PersonalityTraits.HUMOUR, 10);
        traits.put(PersonalityTraits.FRIENDLINESS, -50);
        traits.put(PersonalityTraits.ROMANCE, -30);
        traits.put(PersonalityTraits.SENSITIVITY, -60); // TODO author: placeholder
        traits.put(PersonalityTraits.PATIENCE, -60); // TODO author: dummy value, set by hand
        return new Personality(traits).withQuirks(Quirk.TASTELESS, Quirk.GOSSIPER, Quirk.EGOMANIAC);
    }
    public static Personality randomPersonality() {
        Random  posorneg = new Random();
        Map<PersonalityTraits, Integer> traits = new EnumMap<>(PersonalityTraits.class);
        for (PersonalityTraits t : PersonalityTraits.values()) {
            if(posorneg.nextDouble() > 0.5) {
                traits.put(t, (int) (Math.random() * 100));
            }
            else{
                traits.put(t, (int) (Math.random() * -100));
            }
        }
        // TODO author: three random quirks, as many as a lab-grown Utopian picks
        List<Quirk> all = new ArrayList<>(List.of(Quirk.values()));
        Collections.shuffle(all, posorneg);
        return new Personality(traits).withQuirks(Set.copyOf(all.subList(0, 3)));
    }
}

