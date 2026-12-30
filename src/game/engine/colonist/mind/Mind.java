package game.engine.colonist.mind;

import game.engine.colonist.ActionManager;
import game.engine.colonist.ColonistTaste;
import game.engine.colonist.desires.Desire;
import game.engine.colonist.mood.Mood;
import game.engine.colonist.mood.MoodShaper;
import game.engine.colonist.mood.Moodlet;
import game.engine.colonist.topics.experience.Experience;
import game.engine.colonist.topics.experience.MoneyExperience;
import game.engine.colonist.topics.experience.OpinionShaper;
import game.engine.colonist.topics.experience.WorldExperience;
import game.engine.event.EventBus;
import game.engine.colonist.desires.DesireSet;
import game.engine.colonist.topics.Topic;
import game.engine.colonist.topics.TopicMemory;
import game.engine.map.MemoryMap;
import game.engine.map.tiles.BuildingSnapshot;
import game.engine.map.tiles.EnviroSnapshot;
import game.engine.relationships.Relationship;
import game.engine.relationships.RelationshipSet;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * One view over everything a Utopian knows, with {@link Ref} as the shared key.
 * <p>
 * The stores stay separate, each with the layout and indexes its job needs:
 * <ul>
 *   <li>{@link #places()}: building and environment snapshots, grouped by type then Ref
 *       ({@code BuildingType} / {@code EnviroType}), with nearest-by-type searches;</li>
 *   <li>{@link #topics()}: generic topics, with an active index for choosing what to talk about;</li>
 *   <li>{@link #people()}: relationships, by the other Utopian's Ref;</li>
 *   <li>{@link #desires()}: wants, bucketed by what blocks them, and indexed by Ref;</li>
 *   <li>{@link #mood()}: moodlets, by what caused them, and the emotions they add up to.</li>
 * </ul>
 * Code with one job uses that store alone (a search for a type of building only touches snapshots).
 * {@link #about(Ref)} is for the rare question "what do I know about this one thing": it looks the Ref up
 * in each store, a hash lookup apiece, and nothing is copied or stored together.
 * <p>
 * Anything that happens to a Utopian is an {@link Experience}, fired on their own bus
 * ({@code ActionManager.experience}) from any thread and delivered at the start of their next tick on their own
 * thread. The mind {@link #subscribe subscribes} its topics ({@link OpinionShaper}) and desire wake-ups to that bus;
 * the noticers subscribe themselves ({@code NoticerRegistry}).
 */
public final class Mind {

    /** Everything a Utopian knows about one thing. Facets that don't apply, or aren't known, are null (desires, moodlets: empty). */
    public record Knowledge(Ref ref, BuildingSnapshot building, EnviroSnapshot enviro, Topic topic,
                            Relationship relationship, List<Desire> desires, List<Moodlet> moodlets) {
        public boolean knowsAnything() {
            return building != null || enviro != null || topic != null || relationship != null || !desires.isEmpty()
                    || !moodlets.isEmpty();
        }
    }

    private final MemoryMap places;
    private final TopicMemory topics;
    private final RelationshipSet people;
    private final DesireSet desires;
    private final Mood mood;

    /** How much they like each flavour: shapes food opinions. Chosen in the Utopilab, else random. */
    private volatile ColonistTaste taste = ColonistTaste.random(ThreadLocalRandom.current());

    public Mind(MemoryMap places, TopicMemory topics, RelationshipSet people, DesireSet desires, Mood mood) {
        this.places = places;
        this.topics = topics;
        this.people = people;
        this.desires = desires;
        this.mood = mood;
    }

    public MemoryMap places()       { return places; }
    public TopicMemory topics()     { return topics; }
    public RelationshipSet people() { return people; }
    public DesireSet desires()      { return desires; }
    public Mood mood()              { return mood; }

    public ColonistTaste taste() { return taste; }
    public void setTaste(ColonistTaste taste) { this.taste = taste == null ? ColonistTaste.neutral() : taste; }

    /**
     * Hooks this mind onto its Utopian's bus, once, when their ActionManager is made. Every experience can shape
     * topics and opinions, then mood; seeing a building or the wallet changing can free desires that were blocked on it.
     */
    public void subscribe(ActionManager am, EventBus<Experience> events) {
        events.subscribeAll(e -> OpinionShaper.react(e, topics, taste, am.getColonist().getPersonality(), am.getTime().tick()));
        MoodShaper moodShaper = new MoodShaper(mood, topics, people, am.getColonist().getPersonality());
        events.subscribeAll(e -> moodShaper.react(e, am.getTime().tick())); // after opinions, which it reads
        events.subscribe(WorldExperience.Saw.class, e ->
                desires.onBuildingRemembered(e.building().type(), am, am.getTime().tick()));
        events.subscribe(MoneyExperience.WalletChanged.class, e ->
                desires.onWalletChanged(am.getColonist().getWallet().getBalance(), am, am.getTime().tick()));
    }

    /** What this Utopian knows about {@code ref}, gathered from each store that can hold it. */
    public Knowledge about(Ref ref) {
        BuildingSnapshot building = ref.kind() == Ref.Kind.BUILDING ? places.getBuildingSnap(ref) : null;
        EnviroSnapshot enviro = ref.kind() == Ref.Kind.ENVIRO ? places.getEnviroSnap(ref) : null;
        Relationship relationship = ref.kind() == Ref.Kind.UTOPIAN ? people.get(ref) : null;
        return new Knowledge(ref, building, enviro, topics.get(ref), relationship, desires.about(ref), mood.about(ref));
    }
}
