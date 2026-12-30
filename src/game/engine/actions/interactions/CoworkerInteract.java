package game.engine.actions.interactions;

import game.engine.colonist.topics.Subject;
import game.engine.colonist.Colonist;
import game.engine.colonist.personality.Personality;
import game.engine.colonist.personality.PersonalityTraits;
import game.engine.relationships.RelationshipType;

/** A chat between two Utopians at their shared workplace; replaces ChitChat there. */
public class CoworkerInteract extends InteractAction {

    /** Coworkers talk shop more often than they chat. */
    public static final int COOLDOWN = 60;

    public CoworkerInteract(Colonist c1, Colonist c2) {
        super(c1, c2, 5); // max ticks; InteractAction's roll usually ends it sooner
    }

    @Override
    public int baseCooldown() {
        return COOLDOWN;
    }

    @Override
    protected int batteryCostPerTick() {
        return 1; // TODO author: placeholder drain
    }

    @Override
    protected void onTick() {}

    @Override
    public String timelineText() { return (argued() ? "argued with " : "talked shop with ") + c2.getName() + aboutTopic(); }

    @Override
    protected boolean usesTopics() { return true; }

    /** The old one-off coworker effects, applied once the conversation ends. */
    @Override
    protected void onComplete() {
        Personality pers1 = c1.getPersonality();
        Personality pers2 = c2.getPersonality();
        rel1.adjustValue(RelationshipType.PROXIMITY, 2);
        rel2.adjustValue(RelationshipType.PROXIMITY, 2);
        int value = (pers2.getTrait(PersonalityTraits.FRIENDLINESS) / 10 + pers1.getTrait(PersonalityTraits.FRIENDLINESS) / 10) / 4;
        rel1.adjustValue(RelationshipType.PLATONIC, value);
        rel2.adjustValue(RelationshipType.PLATONIC, value);
        if (pers1.getTrait(PersonalityTraits.INFLUENCE) > 50) {
            rel2.adjustValue(RelationshipType.ADMIRATION, 2);
            c1.modFavourability(1);
        }
        c1.setStatus("Talked shop with " + c2.getName());
        c2.setStatus("Talked shop with " + c1.getName());
    }

    @Override
    protected void raiseExperiences(Subject first, Subject second) { raiseConversation(first, second); }
}
