package game.engine.relationships;
import game.engine.actions.interactions.InteractAction;
import game.engine.colonist.Colonist;
import game.engine.colonist.mind.Ref;
import game.engine.colonist.topics.Subject;
import game.engine.colonist.topics.Topic;
import game.engine.colonist.topics.TopicDefaults;
import game.engine.colonist.topics.TopicMemory;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Set;

public class Relationship {
    /** Platonic at or above this: "Best Friends". */
    public static final int BEST_FRIENDS = 80;
    /** Platonic at or below this: "Nemisis". */
    public static final int NEMESIS = -80;
    /** Platonic at or below this (and above {@link #NEMESIS}): "Enemies". */
    public static final int ENEMIES = -50;
    private Colonist other;      // the other colonist this relationship is with
    private String type;



    private Colonist owner;

    private boolean marriagestatus;

    private EnumMap<RelationshipType, Integer> values;
    private EnumMap<RelationshipType, String> types;

    public Relationship(Colonist me,Colonist other, String type) {
        this.topics = new TopicMemory(me.getId());
        this.other = other;
        this.type = type;
        this.values = new EnumMap<>(RelationshipType.class);
        this.types = new EnumMap<>(RelationshipType.class);
        for (RelationshipType rtype : RelationshipType.values()) {
            values.put(rtype, 0);
            types.put(rtype,type);
        }

        this.marriagestatus = false;
        this.owner = me;
    }

    // ----- Interaction cooldown -----
    // Written only inside InteractAction.claim (under its lock); volatile for the social drive's look-ahead.
    private volatile long lastInteraction = Long.MIN_VALUE; // game tick; MIN_VALUE = never

    /** Whether enough time has passed since this pair's last interaction to start {@code action}. */
    public boolean canQueue(InteractAction action, long now) {
        return lastInteraction == Long.MIN_VALUE || now - lastInteraction >= cooldownFor(action);
    }

    /**
     * The action's base cooldown, scaled by closeness (strongest of platonic, romantic, familial,
     * -100..100): close pairs meet up to twice as often, pairs who dislike each other up to 1.5x less.
     */
    public int cooldownFor(InteractAction action) {
        return cooldownFor(action.baseCooldown());
    }

    public int cooldownFor(int baseCooldown) {
        return baseCooldown * (200 - closeness()) / 200;
    }

    /**
     * The first tick the owner would be up for an interaction with this base cooldown again, by their own side of
     * the relationship; Long.MIN_VALUE if they never interacted.
     */
    public long readyAt(int baseCooldown) {
        long last = lastInteraction;
        return last == Long.MIN_VALUE ? Long.MIN_VALUE : last + cooldownFor(baseCooldown);
    }

    /** Strongest of platonic, romantic and familial, clamped to -100..100. */
    public int closeness() {
        int closeness = Math.max(getValue(RelationshipType.PLATONIC),
                Math.max(getValue(RelationshipType.ROMANTIC), getValue(RelationshipType.FAMILIAL)));
        return Math.clamp(closeness, -100, 100);
    }

    public void recordInteraction(long now) { lastInteraction = now; }

    // ----- Topics (docs/TOPICS_SYSTEM.md) -----
    // Topics specific to this relationship, and every generic topic the pair has discussed.
    private final TopicMemory topics; // the owner's, for their opinions
    private final Set<Ref> discussed = new HashSet<>();

    public TopicMemory getTopics() { return topics; }

    public synchronized boolean hasDiscussed(Ref ref) { return discussed.contains(ref); }
    public boolean hasDiscussed(Subject subject) { return hasDiscussed(subject.ref()); }

    /** The owner talked about {@code subject} with the other Utopian: it becomes (or reignites) a topic here. */
    public void recordDiscussion(Subject subject, String description, int pleasantness, int opinion, long tick) {
        synchronized (this) { discussed.add(subject.ref()); }
        if (topics.reignite(subject, Topic.Source.DID, tick) == null) {
            topics.add(new Topic(subject, description, TopicDefaults.privacy(subject), pleasantness, opinion,
                    Topic.Source.DID.startPotency(), tick), tick);
        }
    }

    public Colonist getOther() {
        return other;
    }
    public void setType(String type){
        this.type = type;

    }
    public  EnumMap<RelationshipType, Integer> getValues(){
        if(this != null){return values;}
        return null;
    }

    public String getOtherName() {
        return other.getName();
    }

    public String getType() {
        int strongestrel = 0;
        String type = this.type;

        for(RelationshipType relationshipType: RelationshipType.values()){
            if(Math.abs(values.get(relationshipType))> strongestrel && relationshipType != RelationshipType.PROXIMITY){
                type = types.get(relationshipType);
                strongestrel = Math.abs(values.get(relationshipType));

            }

        }
        return type;
    }

    /** The label for no particular feeling ("None"), what {@link #getType()} falls back to. */
    public String baseType() { return type; }

    public String getTypeAdv(RelationshipType type){
        return types.get(type);
    }


    public void setValue(RelationshipType type, int value) {
        values.put(type, value);
    }

    public void setTypeAdv(RelationshipType type,String type2){
        this.types.put(type,type2);
    }

    public void adjustValue(RelationshipType type, int delta) {
        int current = Math.clamp((long) values.get(type) + delta, -100, 100);
        values.put(type, current);
        RelationshipType t;

        switch (type) {
            case PLATONIC:
                t = RelationshipType.PLATONIC;
                if (current >= BEST_FRIENDS) setTypeAdv(t,"Best Friends");
                else if (current >= 50) setTypeAdv(t,"Friends");
                else if (current <= NEMESIS) setTypeAdv(t,"Nemisis");
                else if (current <= ENEMIES) setTypeAdv(t,"Enemies");
                else setTypeAdv(t, this.type); // back between the thresholds: no label
                break;

            case FAMILIAL:
                t = RelationshipType.FAMILIAL;
                if (current < 0) setTypeAdv(t,"Poor Family Relationship");
                if (current >= 70) setTypeAdv(t,"Strong Family Bond");
                break;

            case ROMANTIC:
                t = RelationshipType.ROMANTIC;
                int otherVal = other.getRelationships()
                        .get(owner)
                        .getValue(RelationshipType.ROMANTIC);
                int feelingDiff = current - otherVal;


                if (feelingDiff > 20) {
                    setTypeAdv(t,"Unrequited Love");
                } else if (feelingDiff < -20) {
                    setTypeAdv(t,"Stalker");
                } else {

                    if (current >= 80 && !marriagestatus) {
                        owner.setTaken(true);
                        other.setTaken(true);
                    } else if (current >= 50) {

                        setTypeAdv(t,"Lover");
                        if (owner.getPersonality().getMono() && other.getPersonality().getMono()) {
                            owner.setTaken(true);
                            other.setTaken(true);
                        }
                    }
                }


                if (current < 40) {
                    if (marriagestatus || getTypeAdv(RelationshipType.ROMANTIC).equals("Lover") || getTypeAdv(RelationshipType.ROMANTIC).equals("Engaged")) {

                        owner.setTaken(false);
                        other.setTaken(false);
                        setTypeAdv(t,"Broken Up");
                    };
                }
                break;


            case SEXUAL:
                t = RelationshipType.SEXUAL;
                if (current <= -20) setTypeAdv(t,"Disgusted");
                if (current >= 20) setTypeAdv(t,"Attracted");
                break;
            case ADMIRATION:
                t = RelationshipType.ADMIRATION;
                if (current <= 30) setTypeAdv(t,this.type);
                if (current >= 30) setTypeAdv(t,"Idol");
                if(current >= 50) setTypeAdv(t,"Hero");
                if (current >= 500) setTypeAdv(t,"Prophet");
                if (current >= 1000) setTypeAdv(t,"God");
        }
    }



    @Override
    public String toString() {
        return type + " with " + other.getName();
    }

    public void setMarriagestatus(Boolean mstatus){
        marriagestatus =mstatus;
    }

    public boolean isMarriagestatus() {
        return marriagestatus;
    }

    public int getValue(RelationshipType relationshipType) {
        return values.getOrDefault(relationshipType,0);
    }


}