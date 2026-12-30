package game.engine.colonist.mood.reactions;

import game.engine.actions.colonistActions.genericMacroActions.MacroAction;
import game.engine.colonist.mood.Emotion;

/**
 * One way a Utopian may respond when an emotion has been extreme for a while. Several can answer the same emotion:
 * how well each {@link #fit fits} this Utopian and their circumstances decides which one happens, so the same grief
 * can send one home and another to a friend. Shared between Utopians, so keep it stateless; add new ones to
 * {@link ReactionRegistry}.
 */
public interface EmotionReaction {

    /** What it is a response to. */
    Emotion emotion();

    /**
     * How well it suits them now: 0 if it doesn't at all (no home to go to, no friend to turn to), else its weight
     * against the other reactions to this emotion. By convention around 50 for someone unremarkable, up to about 100.
     */
    int fit(ReactionContext ctx);

    /** What they do about it. While it runs they start no work, leisure or conversations; food and sleep still win. */
    MacroAction start(ReactionContext ctx);

    /** For the timeline, after their name: "withdrew, overwhelmed by sadness". */
    String describe();
}
