package game.engine.event.timeline;

import game.engine.colonist.Colonist;
import game.engine.colonist.career.profession.ProfessionRegistry;
import game.engine.colonist.personality.Personality;
import game.engine.event.GameEventBus;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TimelineTest {

    private static Colonist colonist(String name) {
        return new Colonist(null, name, ProfessionRegistry.get("Unemployed"), 30, 1000, 1, 'F', new Personality(Map.of()));
    }

    private static void fire(GameEventBus bus, Importance importance, Colonist who, String text) {
        fire(bus, importance, Category.OTHER, who, text);
    }

    private static void fire(GameEventBus bus, Importance importance, Category category, Colonist who, String text) {
        bus.timeline().fire(new TimelineEntry(null, importance, category, who, text));
    }

    @Test
    void filtersByCategory() {
        GameEventBus bus = new GameEventBus();
        Timeline timeline = new Timeline(bus, null);
        Colonist jeff = colonist("Jeff");
        fire(bus, Importance.PERSONAL, Category.HEALTH, jeff, "ate");
        fire(bus, Importance.NOTABLE, Category.SOCIAL, jeff, "now sees Troy as Friends");
        fire(bus, Importance.PERSONAL, Category.JOB, jeff, "planted Wheat");
        fire(bus, Importance.MINUTE, Category.JOB, jeff, "tended a plant");
        fire(bus, Importance.MINUTE, Category.OTHER, jeff, "moved");

        Set<Importance> all = EnumSet.range(Importance.PERSONAL, Importance.URGENT);
        assertEquals(List.of("planted Wheat", "ate"),
                texts(timeline.entries(all, EnumSet.of(Category.JOB, Category.HEALTH), null)));
        assertEquals(List.of(), texts(timeline.entries(all, EnumSet.noneOf(Category.class), null)));
        assertEquals(List.of("tended a plant"), texts(timeline.minuteEntries(EnumSet.of(Category.JOB), null)));
    }

    @Test
    void filtersByImportanceAndColonistNewestFirst() {
        GameEventBus bus = new GameEventBus();
        Timeline timeline = new Timeline(bus, null);
        Colonist jeff = colonist("Jeff");
        Colonist troy = colonist("Troy");
        fire(bus, Importance.PERSONAL, jeff, "ate");
        fire(bus, Importance.NOTABLE, troy, "now sees Jeff as Friends");
        fire(bus, Importance.URGENT, jeff, "has started to starve");
        fire(bus, Importance.MINUTE, jeff, "moved");

        Set<Importance> all = EnumSet.range(Importance.PERSONAL, Importance.URGENT);
        assertEquals(List.of("has started to starve", "now sees Jeff as Friends", "ate"), texts(timeline.entries(all, null)));
        assertEquals(List.of("has started to starve", "ate"), texts(timeline.entries(all, jeff)));
        // Any mix of levels, not just "this one and above"
        assertEquals(List.of("has started to starve", "ate"),
                texts(timeline.entries(EnumSet.of(Importance.PERSONAL, Importance.URGENT), null)));
        assertEquals(List.of(), texts(timeline.entries(EnumSet.noneOf(Importance.class), null)));
        assertEquals(List.of("moved"), texts(timeline.minuteEntries(null)));
    }

    private static List<String> texts(List<TimelineEntry> entries) {
        return entries.stream().map(TimelineEntry::text).toList();
    }

    @Test
    void minuteFloodNeverPushesOutMainEntries() {
        GameEventBus bus = new GameEventBus();
        Timeline timeline = new Timeline(bus, null);
        Colonist jeff = colonist("Jeff");
        fire(bus, Importance.URGENT, jeff, "collapsed from exhaustion");
        for (int i = 0; i < Timeline.CAP + 1000; i++) fire(bus, Importance.MINUTE, jeff, "moved " + i);

        assertEquals(1, timeline.entries(EnumSet.of(Importance.URGENT), null).size());
        List<TimelineEntry> minute = timeline.minuteEntries(null);
        assertEquals(Timeline.CAP, minute.size());
        assertEquals("moved " + (Timeline.CAP + 999), minute.get(0).text()); // newest kept
        assertEquals("moved 1000", minute.get(Timeline.CAP - 1).text());   // oldest 1000 dropped
    }
}
