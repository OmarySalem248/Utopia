package game.engine.colonist.topics;

/**
 * General subjects that are not one specific object ("work", rather than one workplace).
 * Categories are never destroyed, so a category topic never goes stale.
 * Add a constant here for each new kind of general topic.
 */
public enum TopicCategory {
    // TODO author: placeholder privacy, pleasantness and starting opinion
    WORK("Work", 0, 0, 0),
    // What a mood can be about that isn't an object; no conversation topics come from these yet
    HUNGER("Hunger", 0, 0, 0),
    REST("Rest", 0, 0, 0),
    HOME("Home", 0, 0, 0),
    COMPANY("Company", 0, 0, 0);

    private final String description;
    private final int privacy;
    private final int pleasantness;
    private final int defaultOpinion;

    TopicCategory(String description, int privacy, int pleasantness, int defaultOpinion) {
        this.description = description;
        this.privacy = privacy;
        this.pleasantness = pleasantness;
        this.defaultOpinion = defaultOpinion;
    }

    public String description()  { return description; }
    public int privacy()         { return privacy; }
    public int pleasantness()    { return pleasantness; }
    public int defaultOpinion()  { return defaultOpinion; }
}
