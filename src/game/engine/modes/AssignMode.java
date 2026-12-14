package game.engine.modes;

import game.engine.colonist.Colonist;

/**
 * Tracks global assign mode state: the next building clicked on the map becomes this colonist's
 * workplace or home, depending on the {@link Target}. Held on Game, like BuildMode.
 */
public class AssignMode {

    /** What a click on the map assigns. */
    public enum Target { WORKPLACE, HOME }

    private boolean active = false;
    private Colonist colonist = null;
    private Target target = Target.WORKPLACE;

    public void enter(Colonist colonist, Target target) {
        this.active   = true;
        this.colonist = colonist;
        this.target   = target;
    }

    public void exit() {
        this.active   = false;
        this.colonist = null;
    }

    public boolean isActive()      { return active; }
    public Colonist getColonist()  { return colonist; }
    public Target getTarget()      { return target; }

    /** Active for {@code colonist}, picking a {@code target}. */
    public boolean isPicking(Colonist colonist, Target target) {
        return active && this.colonist == colonist && this.target == target;
    }
}
