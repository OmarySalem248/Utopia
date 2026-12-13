package game.engine.colonist.desires;

import game.engine.buildings.BuildingType;
import game.engine.colonist.ActionManager;
import game.engine.colonist.mind.Ref;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.TreeMap;

/**
 * Files each desire in one bucket by its {@link Blocker}, so nothing ever scans every desire:
 * <ul>
 *   <li>waiting for a building: re-checked only when one of that type is remembered;</li>
 *   <li>waiting for credits: kept by price, re-checked only once the wallet reaches it;</li>
 *   <li>cooling down: ordered by wake tick, only the head is looked at;</li>
 *   <li>ready: ordered by urgency, so choosing one is a peek.</li>
 * </ul>
 * Removal is lazy: a dropped desire is skipped when a bucket reaches it. Ready desires are re-sorted
 * once a game day, since urgency grows by the day.
 */
public class BucketedDesireSet implements DesireSet {

    private final Map<String, Desire> byKey = new LinkedHashMap<>();
    /** Desires by what they're about (the mind's shared key), for {@link #about}. */
    private final Map<Ref, List<Desire>> bySubject = new HashMap<>();
    private final Map<BuildingType, List<Desire>> waitingForBuilding = new EnumMap<>(BuildingType.class);
    private final TreeMap<Integer, List<Desire>> waitingForCredits = new TreeMap<>();
    private final PriorityQueue<Desire> cooling = new PriorityQueue<>(Comparator.comparingLong(Desire::getCooldownUntil));
    /** Blockers this set has no bucket for: re-checked on every decision. */
    private final List<Desire> otherBlocked = new ArrayList<>();

    private long sortTick = 0;
    private PriorityQueue<Desire> ready = newReadyQueue();

    private PriorityQueue<Desire> newReadyQueue() {
        // Urgency at sortTick, highest first; earliest noticed breaks ties
        return new PriorityQueue<>(Comparator.<Desire>comparingInt(d -> -d.urgency(sortTick))
                .thenComparingLong(Desire::getNoticedTick));
    }

    @Override
    public synchronized boolean add(Desire desire, ActionManager am, long now) {
        if (byKey.containsKey(desire.key())) return false;
        byKey.put(desire.key(), desire);
        if (desire.subject() != null) bySubject.computeIfAbsent(desire.subject(), r -> new ArrayList<>()).add(desire);
        file(desire, am, now);
        return true;
    }

    @Override
    public synchronized void remove(String key) {
        Desire d = byKey.remove(key);
        if (d != null && d.subject() != null) {
            List<Desire> same = bySubject.get(d.subject());
            if (same != null) {
                same.remove(d);
                if (same.isEmpty()) bySubject.remove(d.subject());
            }
        }
        if (d != null) d.drop();
    }

    @Override
    public synchronized boolean has(String key) { return byKey.containsKey(key); }

    @Override
    public synchronized List<Desire> about(Ref subject) {
        List<Desire> same = bySubject.get(subject);
        return same == null ? List.of() : List.copyOf(same);
    }

    @Override
    public synchronized Desire best(ActionManager am, long now) {
        resortIfNewDay(now);
        while (!cooling.isEmpty() && (cooling.peek().isDropped() || cooling.peek().getCooldownUntil() <= now)) {
            Desire d = cooling.poll();
            if (!d.isDropped()) file(d, am, now);
        }
        if (!otherBlocked.isEmpty()) refile(new ArrayList<>(otherBlocked), am, now, otherBlocked);

        Desire d;
        while ((d = ready.peek()) != null) {
            if (d.isDropped()) { ready.poll(); continue; }
            if (!d.stillWanted(am)) {
                ready.poll();
                remove(d.key());
                continue;
            }
            if (d.blocker(am, now) != null) { // e.g. spent the credits meanwhile
                ready.poll();
                file(d, am, now);
                continue;
            }
            return d;
        }
        return null;
    }

    @Override
    public synchronized void onBuildingRemembered(BuildingType type, ActionManager am, long now) {
        List<Desire> waiting = waitingForBuilding.remove(type);
        if (waiting != null) refile(waiting, am, now, null);
    }

    @Override
    public synchronized void onWalletChanged(int balance, ActionManager am, long now) {
        Map<Integer, List<Desire>> affordable = waitingForCredits.headMap(balance, true);
        if (affordable.isEmpty()) return;
        List<Desire> waking = new ArrayList<>();
        affordable.values().forEach(waking::addAll);
        affordable.clear();
        refile(waking, am, now, null);
    }

    @Override
    public synchronized List<Desire> all() { return List.copyOf(byKey.values()); }

    /** Puts a desire into the bucket for its current blocker. */
    private void file(Desire d, ActionManager am, long now) {
        Blocker b = d.blocker(am, now);
        switch (b) {
            case null -> ready.add(d);
            case Blocker.NeedsBuilding nb -> waitingForBuilding.computeIfAbsent(nb.type(), k -> new ArrayList<>()).add(d);
            case Blocker.NeedsCredits nc -> waitingForCredits.computeIfAbsent(nc.credits(), k -> new ArrayList<>()).add(d);
            case Blocker.Cooldown c -> cooling.add(d);
            default -> otherBlocked.add(d);
        }
    }

    private void refile(List<Desire> desires, ActionManager am, long now, List<Desire> clear) {
        if (clear != null) clear.clear();
        for (Desire d : desires) if (!d.isDropped()) file(d, am, now);
    }

    /** Urgency grows by the day, so the ready order may change once a day: rebuild it then. */
    private void resortIfNewDay(long now) {
        if (now / Desire.TICKS_PER_DAY == sortTick / Desire.TICKS_PER_DAY && now >= sortTick) return;
        List<Desire> held = new ArrayList<>(ready);
        sortTick = now;
        ready = newReadyQueue();
        for (Desire d : held) if (!d.isDropped()) ready.add(d);
    }
}
