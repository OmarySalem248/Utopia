package game.engine.actions.interactions;

import game.engine.colonist.Colonist;

import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

/**
 * What a Utopian starts with someone nearby: the first {@link #CHOICES choice} in order that wants to happen.
 * To add an interaction, add a choice at the right place in the list (more particular ones first).
 */
public final class InteractionChooser {

    /** The pair and their circumstances, as the social check sees them. */
    public record Situation(Colonist me, Colonist them, boolean coworkers, RandomGenerator rng) {}

    private record Choice(Predicate<Situation> wants, BiFunction<Colonist, Colonist, InteractAction> start) {}

    private static final List<Choice> CHOICES = List.of(
            // Attracted and single: sometimes a flirt
            new Choice(s -> FlirtAction.wantsToFlirt(s.me(), s.them(), s.rng()), FlirtAction::new),
            // Disliking them: sometimes an argument
            new Choice(s -> ArgueAction.wantsToArgue(s.me(), s.them(), s.rng()), ArgueAction::new),
            // Both in their shared workplace: talk shop
            new Choice(Situation::coworkers, CoworkerInteract::new),
            // Otherwise small talk
            new Choice(s -> true, ChitChatAction::new));

    private InteractionChooser() {}

    /**
     * The shortest cooldown any interaction this pair could have: the fallback (shop talk for coworkers, else a chat),
     * since flirts and arguments wait at least as long. Before this has passed, no choice can be claimed.
     */
    public static int shortestCooldown(boolean coworkers) {
        return coworkers ? CoworkerInteract.COOLDOWN : ChitChatAction.COOLDOWN;
    }

    public static InteractAction choose(Situation situation) {
        for (Choice c : CHOICES) {
            if (c.wants().test(situation)) return c.start().apply(situation.me(), situation.them());
        }
        throw new IllegalStateException("the last choice always wants to");
    }
}
