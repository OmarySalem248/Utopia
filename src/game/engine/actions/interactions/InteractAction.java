package game.engine.actions.interactions;

import game.engine.actions.colonistActions.genericMacroActions.MacroAction;
import game.engine.colonist.Colonist;
import game.engine.colonist.personality.PersonalityTraits;
import game.engine.colonist.topics.Topic;
import game.engine.colonist.topics.TopicExchange;
import game.engine.event.timeline.Category;
import game.engine.relationships.Relationship;
import game.engine.relationships.RelationshipSet;

import game.engine.colonist.ActionManager;
import game.engine.event.timeline.Importance;

import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

public abstract class InteractAction  extends MacroAction {

    @Override
    public Category timelineCategory() { return Category.SOCIAL; }

    protected final Colonist c1;
    protected final Colonist c2;
    protected final Relationship rel1;
    protected final Relationship rel2;
    protected final int duration; // max length in ticks; a failed roll can end it sooner
    protected int ticksElapsed = 0;

    public InteractAction(Colonist c1, Colonist c2, int duration) {
        super("interact", null);
        this.c1       = c1;
        this.c2       = c2;
        this.duration = duration;

        // Look up or create relationships internally
        this.rel1 = getOrCreate(c1, c2);
        this.rel2 = getOrCreate(c2, c1);
        this.typeBefore1 = rel1.getType();
        this.typeBefore2 = rel2.getType();
    }

    private final String typeBefore1;
    private final String typeBefore2;

    /** Notable timeline entries for each side whose view of the other changed during this interaction. */
    public void recordRelationshipChanges(ActionManager am) {
        if (!Objects.equals(rel1.getType(), typeBefore1)) am.record(Importance.NOTABLE, Category.SOCIAL, c1, seesText(rel1, typeBefore1));
        if (!Objects.equals(rel2.getType(), typeBefore2)) am.record(Importance.NOTABLE, Category.SOCIAL, c2, seesText(rel2, typeBefore2));
    }

    /** "now sees B as Friends", or "no longer sees B as Enemies" when the label has gone. */
    private static String seesText(Relationship rel, String before) {
        String now = rel.getType();
        return Objects.equals(now, rel.baseType())
                ? "no longer sees " + rel.getOtherName() + " as " + before
                : "now sees " + rel.getOtherName() + " as " + now;
    }

    private static final Object CLAIM_LOCK = new Object();

    /**
     * Atomically reserve both colonists for this interaction, so a pair only ever has one
     * conversation going (both used to start their own, doubling the effect). The reservation
     * simply expires after the duration, so an interaction cut short can't leave anyone stuck.
     * Safe across clock threads: neighbours on different threads may both try at once.
     * The initiator's own empty social battery stops it, unless the other is a close companion. The other's battery
     * doesn't count: the initiator can't see it.
     * @return true if both were free and are now reserved
     */
    public boolean claim(long now) {
        synchronized (CLAIM_LOCK) {
            if (c1.isInteractingAt(now) || c2.isInteractingAt(now)) return false;
            if (needsBattery() && !c1.canInteractWith(c2)) return false;
            if (!rel1.canQueue(this, now) || !rel2.canQueue(this, now)) return false;
            c1.setInteractingUntil(now + duration);
            c2.setInteractingUntil(now + duration);
            rel1.recordInteraction(now);
            rel2.recordInteraction(now);
        }
        startTick = now;
        // Outside the claim lock: choosing only takes the topic memories' own locks
        topic = chooseTopic(now);
        return true;
    }

    // ----- Topics (docs/TOPICS_SYSTEM.md) -----
    private long startTick;
    /** What colonist 1 chose to talk about, or null (no topics, or not a conversation). */
    private Topic topic;
    private TopicExchange.Result topicResult;

    /** Whether this interaction is a conversation with a topic (chats, not ordering or buying). */
    protected boolean usesTopics() { return false; }

    /** What colonist 1 brings up, chosen when the interaction is claimed: a generic or relationship topic by default. */
    protected Topic chooseTopic(long now) {
        return usesTopics() ? TopicExchange.choose(c1, rel1, now, ThreadLocalRandom.current()) : null;
    }

    /** Talking about {@code topic} once the interaction ends: opinions and relationships, by default. */
    protected TopicExchange.Result discussTopic(Topic topic, long tick) {
        return TopicExchange.discuss(c1, c2, rel1, rel2, topic, tick);
    }

    public Topic getTopic() { return topic; }

    /** The game tick this interaction has reached. */
    protected long currentTick() { return startTick + ticksElapsed; }
    public TopicExchange.Result getTopicResult() { return topicResult; }

    /** Whether talking about the topic turned into an argument. */
    protected boolean argued() { return topicResult != null && topicResult.argued(); }

    /** " about <topic>" for timeline text, or "" with no topic. */
    protected String aboutTopic() {
        return topic == null ? "" : " about " + topic.getDescription();
    }

    /** Ticks before the same pair can have this interaction again; the relationship scales it. */
    public abstract int baseCooldown();

    /** The action queue runs execute(); an interaction advances one tick per call. */
    @Override
    public boolean execute() {
        return tick();
    }

    /** Interactions have no micro actions. */
    @Override
    public void updateQueue() {}

    /** Called each tick — returns true when complete: at the max duration, or when the roll says so. */
    public boolean tick() {
        onTick();
        int cost = batteryCostPerTick();
        c1.drainSocialBattery(cost);
        c2.drainSocialBattery(cost);
        ticksElapsed++;
        if (ticksElapsed >= duration || keepGoingRoll() < 50) {
            onComplete();
            // The existing platonic change is in; now the opinions on the topic have their say
            if (topic != null) topicResult = discussTopic(topic, currentTick());
            // Free both for their next conversation (claim reserved them for the full max duration)
            c1.setInteractingUntil(Long.MIN_VALUE);
            c2.setInteractingUntil(Long.MIN_VALUE);
            setComplete(true); // so whoever queued it (e.g. OrderFoodAction) can see it's over
            return true;
        }
        return false;
    }

    /**
     * d100 + colonist 1's friendliness/4 + both sides' closeness/8 (each term -25..25).
     * Only colonist 1's personality counts, so an unsociable initiator alone cuts it short;
     * a strong relationship, on either side, can make up for it.
     */
    private int keepGoingRoll() {
        int roll = ThreadLocalRandom.current().nextInt(1, 101);
        return roll + rollBonus() + c1.getPersonality().getTrait(PersonalityTraits.FRIENDLINESS) / 4
                + (rel1.closeness() + rel2.closeness()) / 8;
    }

    /** Added to every keep-going roll; above 0 makes this interaction hard to cut short. */
    protected int rollBonus() { return 0; }

    /** Whether an empty social battery stops this interaction from starting (see {@link #claim}). */
    protected boolean needsBattery() { return true; }

    /** Social battery each participant loses per tick of this interaction. */
    protected abstract int batteryCostPerTick();

    /** Partial effects applied each tick. */
    protected abstract void onTick();

    /** Final resolution when duration is reached. */
    protected abstract void onComplete();

    private Relationship getOrCreate(Colonist owner, Colonist other) {
        RelationshipSet rels = owner.getRelationships();
        synchronized (rels) { // same lock as RelationshipSet's methods: get-then-add is atomic
            Relationship rel = rels.get(other);
            if (rel == null) {
                rel = new Relationship(owner, other, "None");
                rels.addRelationship(rel);
            }
            return rel;
        }
    }
}
