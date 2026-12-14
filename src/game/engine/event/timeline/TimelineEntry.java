package game.engine.event.timeline;

import game.engine.event.domain.TimelineEvent;
import game.engine.colonist.Colonist;
import game.engine.time.GameTime;

/** One thing a colonist did; fired on the timeline bus. {@code time} is null before the first tick. */
public record TimelineEntry(GameTime time, Importance importance, Category category, Colonist colonist, String text) implements TimelineEvent {

    @Override
    public String toString() {
        String when = time == null ? "--" : String.format("D%d %02d:%02d", time.day(), time.hour(), time.minute());
        return when + "  " + colonist.getName() + " " + text;
    }
}
