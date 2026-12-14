package game.engine.colonist.mind;

import game.engine.buildings.BuildingType;
import game.engine.colonist.ActionManager;
import game.engine.colonist.ColonistTaste;
import game.engine.colonist.desires.Desire;
import game.engine.colonist.desires.Noticer;
import game.engine.colonist.desires.NoticerRegistry;
import game.engine.colonist.personality.Personality;
import game.engine.colonist.topics.experience.Experience;
import game.engine.colonist.topics.experience.MoneyExperience;
import game.engine.colonist.topics.experience.OpinionShaper;
import game.engine.colonist.topics.experience.WorldExperience;
import game.engine.time.GameTime;
import game.engine.colonist.desires.DesireSet;
import game.engine.colonist.topics.Topic;
import game.engine.colonist.topics.TopicMemory;
import game.engine.map.MemoryMap;
import game.engine.map.tiles.BuildingSnapshot;
import game.engine.map.tiles.EnviroSnapshot;
import game.engine.relationships.Relationship;
import game.engine.relationships.RelationshipSet;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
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
 *   <li>{@link #desires()}: wants, bucketed by what blocks them, and indexed by Ref.</li>
 * </ul>
 * Code with one job uses that store alone (a search for a type of building only touches snapshots).
 * {@link #about(Ref)} is for the rare question "what do I know about this one thing": it looks the Ref up
 * in each store, a hash lookup apiece, and nothing is copied or stored together.
 * <p>
 * The mind is also the Utopian's one inbox. Anything that happens to them is {@link #perceive perceived} as an
 * {@link Experience}, from any thread, and {@link #absorb absorbed} at the start of their next tick on their own
 * thread: each experience goes to the topics ({@link OpinionShaper}) and to the desires (wake-ups and noticers).
 */
public final class Mind {

    /** Everything a Utopian knows about one thing. Facets that don't apply, or aren't known, are null (desires: empty). */
    public record Knowledge(Ref ref, BuildingSnapshot building, EnviroSnapshot enviro, Topic topic,
                            Relationship relationship, List<Desire> desires) {
        public boolean knowsAnything() {
            return building != null || enviro != null || topic != null || relationship != null || !desires.isEmpty();
        }
    }

    private final MemoryMap places;
    private final TopicMemory topics;
    private final RelationshipSet people;
    private final DesireSet desires;

    /** Experiences since the last tick, possibly from other threads (Payroll, the wallet). */
    private final List<Experience> inbox = new ArrayList<>();
    /** How much they like each flavour: shapes food opinions. Chosen in the Utopilab, else random. */
    private volatile ColonistTaste taste = ColonistTaste.random(ThreadLocalRandom.current());

    public Mind(MemoryMap places, TopicMemory topics, RelationshipSet people, DesireSet desires) {
        this.places = places;
        this.topics = topics;
        this.people = people;
        this.desires = desires;
    }

    public MemoryMap places()       { return places; }
    public TopicMemory topics()     { return topics; }
    public RelationshipSet people() { return people; }
    public DesireSet desires()      { return desires; }

    public ColonistTaste taste() { return taste; }
    public void setTaste(ColonistTaste taste) { this.taste = taste == null ? ColonistTaste.neutral() : taste; }

    /** Something happened to this Utopian. Safe from any thread; it is absorbed on their next tick. */
    public void perceive(Experience experience) {
        synchronized (inbox) { inbox.add(experience); }
    }

    /**
     * Take in everything perceived since the last tick, on the Utopian's own thread: topics and opinions first,
     * then desires (blocked ones a new building or more money may free, then each noticer whose experience types
     * came up, once however many times they did).
     */
    public void absorb(ActionManager am, GameTime time) {
        List<Experience> batch;
        synchronized (inbox) {
            if (inbox.isEmpty()) return;
            batch = new ArrayList<>(inbox);
            inbox.clear();
        }
        long now = time.tick();
        Personality personality = am.getColonist().getPersonality();
        Set<Class<? extends Experience>> kinds = new LinkedHashSet<>();
        Set<BuildingType> seenTypes = EnumSet.noneOf(BuildingType.class);
        for (Experience e : batch) {
            OpinionShaper.react(e, topics, taste, personality, now);
            kinds.add(e.getClass());
            if (e instanceof WorldExperience.Saw(var building)) seenTypes.add(building.type());
        }

        for (BuildingType type : seenTypes) desires.onBuildingRemembered(type, am, now);
        if (kinds.contains(MoneyExperience.WalletChanged.class)) {
            desires.onWalletChanged(am.getColonist().getWallet().getBalance(), am, now);
        }
        Set<Noticer> noticers = new LinkedHashSet<>();
        for (Class<? extends Experience> kind : kinds) noticers.addAll(NoticerRegistry.forTrigger(kind));
        for (Noticer noticer : noticers) noticer.notice(am, desires, time);
    }

    /** What this Utopian knows about {@code ref}, gathered from each store that can hold it. */
    public Knowledge about(Ref ref) {
        BuildingSnapshot building = ref.kind() == Ref.Kind.BUILDING ? places.getBuildingSnap(ref) : null;
        EnviroSnapshot enviro = ref.kind() == Ref.Kind.ENVIRO ? places.getEnviroSnap(ref) : null;
        Relationship relationship = ref.kind() == Ref.Kind.UTOPIAN ? people.get(ref) : null;
        return new Knowledge(ref, building, enviro, topics.get(ref), relationship, desires.about(ref));
    }
}
