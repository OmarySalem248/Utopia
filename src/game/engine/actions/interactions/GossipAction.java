package game.engine.actions.interactions;

import game.engine.colonist.topics.Subject;
import game.engine.colonist.Colonist;
import game.engine.colonist.personality.Quirk;
import game.engine.relationships.Relationship;
import game.engine.relationships.RelationshipType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Colonist 1 (U1) talks to colonist 2 (U2) about someone who isn't there (U3): nice things if U1 likes U3, bad things
 * if not. It changes what U2 thinks of U1 and of U3 by {@link #react}. U1 doesn't know what U2 thinks of U3 (no mind
 * reading), so gossip about someone U2 hasn't met forms U2's first impression.
 * TODO author: every number here is a placeholder.
 */
public class GossipAction extends InteractAction {

    public static final int COOLDOWN = 180;
    /** "A bit" of liking or disliking. */
    static final int BIT = 3;
    /** "A lot". */
    static final int LARGE = 10;
    /** How strongly U1 has to feel about U3 (|platonic|) to gossip about them... */
    static final int FEELING = 20;
    /** ...and a {@link Quirk#GOSSIPER}. */
    static final int GOSSIPER_FEELING = 10;
    /** Chance in 100 of gossiping when there is someone to gossip about... */
    static final int CHANCE = 15;
    /** ...and for a Gossiper. */
    static final int GOSSIPER_CHANCE = 40;

    /** How much U2's liking of U1 and of U3 changes. */
    record Shift(int toTeller, int toSubject) {}

    private final Colonist subject;
    private final boolean positive;

    public GossipAction(Colonist c1, Colonist c2, Colonist subject) {
        super(c1, c2, 4);
        this.subject = subject;
        Relationship toSubject = c1.getRelationships().get(subject);
        this.positive = toSubject != null && toSubject.getValue(RelationshipType.PLATONIC) > 0;
    }

    /** Gossip, if the roll says so and there is someone to gossip about; else null. */
    public static GossipAction tryStart(InteractionChooser.Situation s) {
        boolean gossiper = s.me().getPersonality().has(Quirk.GOSSIPER);
        if (s.rng().nextInt(100) >= (gossiper ? GOSSIPER_CHANCE : CHANCE)) return null;
        Colonist subject = subjectFor(s.me(), s.them(), s.present(), s.rng());
        return subject == null ? null : new GossipAction(s.me(), s.them(), subject);
    }

    /**
     * Who {@code me} would gossip about to {@code them}: the person they feel most strongly about (ties at random),
     * at least {@link #FEELING} either way ({@link #GOSSIPER_FEELING} for a Gossiper), who is neither {@code them} nor
     * within reach. Null if no one.
     */
    static Colonist subjectFor(Colonist me, Colonist them, Collection<Colonist> present, RandomGenerator rng) {
        int threshold = me.getPersonality().has(Quirk.GOSSIPER) ? GOSSIPER_FEELING : FEELING;
        List<Colonist> strongest = new ArrayList<>();
        int best = threshold;
        for (Relationship r : me.getRelationships().getAllRelationships()) {
            Colonist other = r.getOther();
            if (other == them || other == me || present.contains(other)) continue;
            int feeling = Math.abs(r.getValue(RelationshipType.PLATONIC));
            if (feeling < best) continue;
            if (feeling > best) {
                strongest.clear();
                best = feeling;
            }
            strongest.add(other);
        }
        return strongest.isEmpty() ? null : strongest.get(rng.nextInt(strongest.size()));
    }

    /**
     * What U2 makes of gossip, from U2's platonic toward the teller (U1) and toward the subject (U3). Liking is ≥ 0.
     * <pre>
     * Positive    | likes U3                    | dislikes U3
     * likes U1    | both +BIT                   | above Nemesis: U3 +BIT; Nemesis: U1 −BIT
     * dislikes U1 | U1 +BIT                     | the one disliked least −BIT (tie: U1)
     *
     * Negative    | likes U3                    | dislikes U3
     * likes U1    | the one liked least −BIT    | U1 +BIT, U3 −BIT
     *             |   (tie: U3, trusting U1)    |
     * dislikes U1 | U1 −LARGE                   | the one disliked most −BIT (tie: U1)
     * </pre>
     */
    static Shift react(boolean positive, int toTeller, int toSubject) {
        boolean likesTeller = toTeller >= 0, likesSubject = toSubject >= 0;
        if (positive) {
            if (likesTeller && likesSubject) return new Shift(BIT, BIT);
            if (likesTeller) return toSubject > Relationship.NEMESIS ? new Shift(0, BIT) : new Shift(-BIT, 0);
            if (likesSubject) return new Shift(BIT, 0);
            return toTeller >= toSubject ? new Shift(-BIT, 0) : new Shift(0, -BIT);
        }
        if (likesTeller && likesSubject) return toSubject <= toTeller ? new Shift(0, -BIT) : new Shift(-BIT, 0);
        if (likesTeller) return new Shift(BIT, -BIT);
        if (likesSubject) return new Shift(-LARGE, 0);
        return toTeller <= toSubject ? new Shift(-BIT, 0) : new Shift(0, -BIT);
    }

    public Colonist getSubject() { return subject; }
    public boolean isPositive() { return positive; }

    @Override public int baseCooldown() { return COOLDOWN; }
    @Override protected int batteryCostPerTick() { return 1; }
    @Override protected void onTick() {}

    @Override
    protected void onComplete() {
        Relationship toSubject = c2.getRelationships().getOrCreate(subject);
        Shift shift = react(positive, rel2.getValue(RelationshipType.PLATONIC),
                toSubject.getValue(RelationshipType.PLATONIC));
        rel2.adjustValue(RelationshipType.PLATONIC, shift.toTeller());
        toSubject.adjustValue(RelationshipType.PLATONIC, shift.toSubject());
        c1.setStatus((positive ? "Told " : "Warned ") + c2.getName() + " about " + subject.getName());
        c2.setStatus(c1.getName() + (positive ? " says nice things about " : " says bad things about ")
                + subject.getName());
    }

    @Override
    public String timelineText() {
        return (positive ? "said nice things about " : "badmouthed ") + subject.getName() + " to " + c2.getName();
    }

    @Override
    protected void raiseExperiences(Subject first, Subject second) { raiseConversation(first, second); }
}
