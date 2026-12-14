package game.engine.buildings;

import game.engine.buildings.events.WorkerAssigned;
import game.engine.buildings.events.WorkerRemoved;
import game.engine.colonist.Colonist;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * A building colonists can be assigned to work at. Each one decides who it accepts with
 * {@link #canAssign}. What kind of building it is (workplace, restaurant...) is its {@link BuildingType}.
 */
public abstract class EmployingBuilding extends Building {

    private final int colonlimit;
    private final ArrayList<Colonist> colonists = new ArrayList<>();

    public EmployingBuilding(String name, int limit, int storage, BuildingType type) {
        super(name, storage, type);
        this.colonlimit = limit;
    }

    /** Whether {@code c} may be assigned to work here (not counting vacancy; see {@link #hasVacancy}). */
    public abstract boolean canAssign(Colonist c);

    public int getColonlimit() { return colonlimit; }
    public ArrayList<Colonist> getColonists() { return colonists; }
    public boolean hasVacancy() { return colonists.size() < colonlimit; }
    public void addColonist(Colonist colonist) {
        colonists.add(colonist);
        events().fire(new WorkerAssigned(colonist));
    }

    public void removeColonist(Colonist colonist) {
        if (colonists.remove(colonist)) events().fire(new WorkerRemoved(colonist));
    }

    // ----- On duty: staff whose work ran here recently (a heartbeat, so nobody has to clock out) -----

    /** A heartbeat older than this many ticks means the colonist is no longer on duty. */
    private static final int ON_DUTY_TICKS = 2;
    private final Map<Colonist, Integer> lastOnDuty = new HashMap<>();

    /** Called each tick an assigned colonist's work runs, once they've reported here. */
    public synchronized void markOnDuty(Colonist c, int tick) {
        if (colonists.contains(c)) lastOnDuty.put(c, tick);
    }

    /** Whether {@code c} is working here right now (not just assigned, and not a visitor). */
    public synchronized boolean isOnDuty(Colonist c, int tick) {
        Integer last = lastOnDuty.get(c);
        return last != null && tick - last <= ON_DUTY_TICKS && colonists.contains(c);
    }

    /** Open: at least one of its staff is on duty. */
    public synchronized boolean isManned(int tick) {
        for (Colonist c : colonists) if (isOnDuty(c, tick)) return true;
        return false;
    }

    @Override
    public String getName() { return name + " " + colonists.size(); }
}
