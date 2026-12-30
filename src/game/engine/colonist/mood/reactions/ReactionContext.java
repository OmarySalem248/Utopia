package game.engine.colonist.mood.reactions;

import game.engine.colonist.ActionManager;
import game.engine.colonist.Colonist;
import game.engine.colonist.mood.Emotion;
import game.engine.colonist.personality.Personality;
import game.engine.colonist.topics.Subject;

/**
 * What a reaction is weighed on, all from the Utopian's own mind: who they are, what they feel and what is mostly
 * behind it ({@code cause}: a person, work, hunger...). Through {@code am} it can reach their memory, their
 * relationships and who is within reach.
 */
public record ReactionContext(ActionManager am, Emotion emotion, Subject cause, long tick) {
    public Colonist colonist()       { return am.getColonist(); }
    public Personality personality() { return colonist().getPersonality(); }
}
