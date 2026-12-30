package game.engine.colonist.drives;

/** Queue priorities the drives give the actions they queue (higher runs first and bumps lower). */
public final class Priority {

    private Priority() {}

    public static final int FOOD       = 12; // over moves home (10) and work
    public static final int MOVE       = 10;
    public static final int REACTION   = 6;  // an extreme emotion, over work; food and sleep still win
    public static final int WORK       = 5;
    public static final int LEISURE    = 4;
    public static final int SOCIAL     = 3;
    /** Sleep, collapsing: nothing outranks them. */
    public static final int SLEEP      = Integer.MAX_VALUE;
}
