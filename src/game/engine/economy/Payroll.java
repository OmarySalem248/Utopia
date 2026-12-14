package game.engine.economy;

import game.engine.Colony;
import game.engine.colonist.Colonist;
import game.engine.event.GameEventBus;
import game.engine.event.timeline.Category;
import game.engine.event.timeline.Importance;
import game.engine.event.timeline.TimelineEntry;
import game.engine.time.GameTime;
import game.engine.time.Tickable;

import java.util.ArrayList;

/**
 * Pays wages once an hour, on the clock thread before colonists tick: every colonist with a
 * workplace who was on shift in the hour just ended gets their hourly pay (industry budget first,
 * then the player pool). A paid hour takes one off their unpaid-hours count; an unpaid one adds
 * one and costs mood. Past {@link #QUIT_AFTER_UNPAID_HOURS} the colonist quits at the end of a shift.
 */
public class Payroll implements Tickable {

    public static final long INTERVAL = 60;
    public static final int QUIT_AFTER_UNPAID_HOURS = 24;
    public static final int UNPAID_MOOD = -2;

    private final Colony colony;
    private final GameEventBus bus;

    public Payroll(Colony colony, GameEventBus bus) {
        this.colony = colony;
        this.bus = bus;
    }

    @Override
    public long tick(GameTime time) {
        payHour(time);
        return INTERVAL;
    }

    /** Pays for the hour that ended at {@code time} (e.g. 09:00 pays for 08:00-09:00). */
    public void payHour(GameTime time) {
        int hour = (time.hour() + 23) % 24;
        int weekday = time.hour() == 0 ? (time.weekday() + 6) % 7 : time.weekday();
        Treasury treasury = colony.getTreasury();
        int paidOut = 0, paid = 0, unpaid = 0;
        for (Colonist c : new ArrayList<>(colony.getColonists())) {
            if (!c.isAlive() || c.getAssignedBuilding() == null) continue;
            if (!c.getSchedule().isWorking(weekday, hour)) continue;
            int pay = treasury.hourlyPay(c);
            if (treasury.payWage(c, pay)) {
                c.recordPaidHour();
                paidOut += pay;
                paid++;
            } else {
                unpaid++;
                c.recordUnpaidHour();
                c.modMood(UNPAID_MOOD);
                bus.timeline().fire(new TimelineEntry(time, Importance.NOTABLE, Category.JOB, c,
                        "wasn't paid for an hour's work (" + c.getUnpaidHours() + " unpaid hours)"));
            }
        }
        if (paid + unpaid > 0) {
            treasury.note("-" + paidOut + "  wages " + String.format("%02d:00", hour) + ": " + paid + " paid"
                    + (unpaid > 0 ? ", " + unpaid + " UNPAID" : ""));
        }
    }
}
