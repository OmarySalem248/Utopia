package game.engine.event.timeline;

import game.engine.colonist.Colonist;
import game.engine.event.GameEventBus;
import game.engine.event.events.ColonistMoveEvent;
import game.engine.time.GameClock;
import game.engine.time.GameTime;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * Everything the colonists do, from TimelineEntry events on the timeline bus (and ColonistMoveEvents on the movement bus, as Minute entries).
 * Minute entries go to their own advanced log, so moves never push older main entries out.
 * Events come from the clock's parallel colonist groups, so every access is synchronized.
 */
public class Timeline {

    // shortcut: oldest entries dropped past 5000; persist or page if full history is needed
    static final int CAP = 5000;

    private final ArrayDeque<TimelineEntry> main = new ArrayDeque<>();
    private final ArrayDeque<TimelineEntry> advanced = new ArrayDeque<>();

    /** @param clock stamps moves (the move event carries no time); may be null in tests */
    public Timeline(GameEventBus bus, GameClock clock) {
        bus.timeline().subscribe(TimelineEntry.class, this::add);
        bus.movement().subscribe(ColonistMoveEvent.class, e -> add(new TimelineEntry(
                now(clock), Importance.MINUTE, Category.OTHER, e.avatar().getColonist(),
                "moved to (" + e.to().col + "," + e.to().row + ")")));
    }

    private static GameTime now(GameClock clock) {
        if (clock == null) return null;
        return new GameTime(clock.getMinute(), clock.getHour(), clock.getDay(), clock.getWeekday(), (int) clock.getTick());
    }

    public synchronized void add(TimelineEntry entry) {
        ArrayDeque<TimelineEntry> log = entry.importance() == Importance.MINUTE ? advanced : main;
        log.addLast(entry);
        if (log.size() > CAP) log.removeFirst();
    }

    /**
     * Main-log entries at any of {@code levels} and in any of {@code categories}, newest first.
     * @param who only this colonist's entries, or null for everyone
     */
    public synchronized List<TimelineEntry> entries(Set<Importance> levels, Set<Category> categories, Colonist who) {
        return filter(main, levels, categories, who);
    }

    /** Main-log entries at any of {@code levels}, in every category. */
    public synchronized List<TimelineEntry> entries(Set<Importance> levels, Colonist who) {
        return entries(levels, EnumSet.allOf(Category.class), who);
    }

    /** The advanced log (Minute entries) in any of {@code categories}, newest first; {@code who} as in {@link #entries}. */
    public synchronized List<TimelineEntry> minuteEntries(Set<Category> categories, Colonist who) {
        return filter(advanced, EnumSet.of(Importance.MINUTE), categories, who);
    }

    /** The advanced log in every category. */
    public synchronized List<TimelineEntry> minuteEntries(Colonist who) {
        return minuteEntries(EnumSet.allOf(Category.class), who);
    }

    private static List<TimelineEntry> filter(ArrayDeque<TimelineEntry> log, Set<Importance> levels,
                                              Set<Category> categories, Colonist who) {
        List<TimelineEntry> out = new ArrayList<>();
        for (Iterator<TimelineEntry> it = log.descendingIterator(); it.hasNext(); ) {
            TimelineEntry e = it.next();
            if (levels.contains(e.importance()) && categories.contains(e.category())
                    && (who == null || e.colonist() == who)) out.add(e);
        }
        return out;
    }
}
