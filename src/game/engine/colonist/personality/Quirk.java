package game.engine.colonist.personality;

/**
 * A yes-or-no personality trait. A Utopian grown in the Utopilab picks {@link game.engine.colonist.UtopianDesign#QUIRKS}
 * of them. Their effects are on social interactions (see each description); Egomaniac, Workaholic and Nerd have none yet. TODO author: all effects are placeholders.
 */
public enum Quirk {
    TASTELESS("Tasteless", "Their jokes can be crude: some laugh, the sensitive take offence. Crude jokes don't offend them."),
    SEDUCTIVE("Seductive", "Flirts more often, and their flirts land more often."),
    GOSSIPER("Gossiper", "Gossips more often, and about people they feel less strongly about."),
    EGOMANIAC("Egomaniac", "No effect yet."),
    WORKAHOLIC("Workaholic", "No effect yet."),
    NERD("Nerd", "No effect yet."),
    ADULTERER("Adulterer", "Flirts while taken, and welcomes flirts while taken: the only way past being taken.");

    private final String label;
    private final String description;

    Quirk(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String label() { return label; }
    public String description() { return description; }
}
