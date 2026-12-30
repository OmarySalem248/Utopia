package game.engine.colonist.mood;

/** What a Utopian can feel, each 0..100 (see {@link Mood}). Anything that cares about one reads that one. */
public enum Emotion {
    JOY("Joy", "Happy"),
    SADNESS("Sadness", "Sad"),
    ANGER("Anger", "Angry"),
    FEAR("Fear", "Afraid"),
    DISGUST("Disgust", "Disgusted");

    private final String label;
    private final String adjective;

    Emotion(String label, String adjective) {
        this.label = label;
        this.adjective = adjective;
    }

    public String label()       { return label; }
    /** How someone feeling mostly this is described. */
    public String adjective()   { return adjective; }
    public boolean isNegative() { return this != JOY; }
}
