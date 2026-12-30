package game.engine.buildings;

import game.engine.buildings.events.ResidentMovedIn;
import game.engine.buildings.events.ResidentMovedOut;
import game.engine.colonist.Colonist;
import game.engine.colonist.topics.experience.HomeExperience;

import game.windows.buildingPanels.BuildingStatPanel;
import game.windows.buildingPanels.DwellingPanel;

import java.util.ArrayList;
import java.util.List;

/**
 * A home. Residents are changed from the Swing thread (the Colonist window) and the clock thread
 * (Utopilab spawns) and read by colonist groups, so the resident list is synchronized.
 * {@link #addResident} and {@link #removeResident} keep the colonist's own {@code getDwelling()} in step.
 */
public abstract class Dwelling extends Building{
    private final int resLimit;

    private final ArrayList<Colonist> residents;


    public Dwelling(String name, int woodCost, int stoneCost, int resLimit, int storage) {
        super(name, storage, BuildingType.DWELLING);
        this.resLimit = resLimit;
        this.residents = new ArrayList<>();
    }

    /** Whether one more resident fits. */
    public synchronized boolean hasRoom() {
        return residents.size() < resLimit;
    }

    public synchronized int getResidentCount() {
        return residents.size();
    }

    public int getResLimit() {
        return resLimit;
    }

    /** A copy of the residents, safe to read from the Swing thread. */
    public synchronized List<Colonist> getResidents() {
        return new ArrayList<>(residents);
    }

    @Override
    public BuildingStatPanel buildPanel() {
        return new DwellingPanel(this);
    }

    /**
     * Moves {@code resident} in, moving them out of any other home first.
     * False (nothing changes) if this home is full.
     */
    public boolean addResident(Colonist resident){
        synchronized (this) {
            if (residents.contains(resident)) return true;
            if (residents.size() >= resLimit) return false;
            residents.add(resident);
        }
        Dwelling old = resident.getDwelling();
        if (old != null && old != this) old.remove(resident);
        resident.setDwelling(this);
        resident.experience(new HomeExperience.MovedIn());
        events().fire(new ResidentMovedIn(resident));
        return true;
    }

    /** Moves {@code resident} out, leaving them homeless. Does nothing if they don't live here. */
    public void removeResident(Colonist resident) {
        if (remove(resident)) resident.experience(new HomeExperience.LostHome());
    }

    /** Takes {@code resident} off the list, whether they are losing their home or moving to another. False if they weren't on it. */
    private boolean remove(Colonist resident) {
        boolean removed;
        synchronized (this) {
            removed = residents.remove(resident);
        }
        if (!removed) return false;
        if (resident.getDwelling() == this) resident.setDwelling(null);
        events().fire(new ResidentMovedOut(resident));
        return true;
    }
}
