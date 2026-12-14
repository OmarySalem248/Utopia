package game.engine.event.handlers;

import game.engine.Game;
import game.engine.event.GameEventBus;
import game.engine.event.ScheduleRequest;

/** Time bus: schedules Tickables on the clock. */
public class TimeHandlers {
    public TimeHandlers(Game game, GameEventBus bus) {
        bus.time().subscribe(ScheduleRequest.class, req -> game.getClock().schedule(req.target(), req.delay()));
    }
}
