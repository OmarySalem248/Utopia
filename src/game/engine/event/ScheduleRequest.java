package game.engine.event;

import game.engine.event.domain.TimeEvent;
import game.engine.time.Tickable;

public record ScheduleRequest(Tickable target, long delay) implements TimeEvent {}