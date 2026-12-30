package game.engine.colonist.mood.reactions;

import game.engine.actions.colonistActions.genericMacroActions.MacroAction;
import game.engine.actions.colonistActions.genericMacroActions.WithdrawAction;
import game.engine.colonist.mind.Ref;
import game.engine.colonist.mood.Emotion;
import game.engine.colonist.personality.PersonalityTraits;
import game.engine.colonist.topics.TopicCategory;

/** Sadness: go home and be left alone for a while. Suits introverts best. */
public final class WithdrawReaction implements EmotionReaction {

    /** The longest they stay in, in ticks. TODO author: placeholder */
    public static final int MAX_TICKS = 360;

    @Override public Emotion emotion() { return Emotion.SADNESS; }

    /** 10 (extrovert) to 110 (introvert). Needs a home; no use when what's wrong is hunger. TODO author: placeholder */
    @Override
    public int fit(ReactionContext ctx) {
        if (ctx.colonist().getDwelling() == null) return 0;
        if (ctx.cause() != null && ctx.cause().ref().equals(Ref.category(TopicCategory.HUNGER))) return 0;
        return 60 - ctx.personality().getTrait(PersonalityTraits.EXTROVERSION) / 2;
    }

    @Override
    public MacroAction start(ReactionContext ctx) { return new WithdrawAction(ctx.am(), ctx.tick() + MAX_TICKS); }

    @Override public String describe() { return "withdrew, overwhelmed by sadness"; }
}
