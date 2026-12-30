package game.engine.actions.interactions;

import game.engine.colonist.mood.Emotion;
import game.engine.colonist.topics.Subject;
import game.engine.colonist.Colonist;
import game.engine.relationships.RelationshipType;

public class ChitChatAction extends InteractAction {

    /** Two game hours between chats (scaled by closeness, see Relationship.cooldownFor). */
    public static final int COOLDOWN = 120;

    public ChitChatAction(Colonist c1, Colonist c2) {
        super(c1, c2, 10); // max ticks; InteractAction's roll usually ends it sooner
    }

    @Override
    public int baseCooldown() {
        return COOLDOWN;
    }

    @Override
    protected int batteryCostPerTick() {
        return 1; // TODO author: placeholder drain
    }

    /** In good spirits they talk longer (and so get on better); when sad they cut it short. TODO author: placeholder */
    @Override
    protected int rollBonus() {
        return (c1.getMood().level(Emotion.JOY) - c1.getMood().level(Emotion.SADNESS)) / 10;
    }

    @Override
    protected void onTick() {
        // Small platonic gain each tick
        rel1.adjustValue(RelationshipType.PLATONIC, 1);
        rel2.adjustValue(RelationshipType.PLATONIC, 1);
    }

    @Override
    public String timelineText() { return (argued() ? "argued with " : "chatted with ") + c2.getName() + aboutTopic(); }

    @Override
    protected boolean usesTopics() { return true; }

    @Override
    protected void onComplete() {
        c1.setStatus("Had a nice chat with " + c2.getName());
        c2.setStatus("Had a nice chat with " + c1.getName());
    }

    @Override
    protected void raiseExperiences(Subject first, Subject second) { raiseConversation(first, second); }
}
