package game.engine.colonist.mood.reactions;

import java.util.List;

/** Every {@link EmotionReaction}. Add one here to give Utopians another way to cope. */
public final class ReactionRegistry {

    public static final List<EmotionReaction> ALL = List.of(
            new WithdrawReaction());
    // Ideas not built yet are in docs/MOOD_SYSTEM.md

    private ReactionRegistry() {}
}
