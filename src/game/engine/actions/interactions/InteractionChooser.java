package game.engine.actions.interactions;

import game.engine.colonist.Colonist;

import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import java.util.random.RandomGenerator;

/**
 * What a Utopian starts with someone nearby: the first {@link #CHOICES choice} in order that wants to happen.
 * To add an interaction, add a choice at the right place in the list (more particular ones first).
 */
public final class InteractionChooser {

    /**
     * The pair and their circumstances, as the social check sees them. {@code present} is everyone in the initiator's
     * reach (they may include {@code them}): who can't be talked about behind their back.
     */
    public record Situation(Colonist me, Colonist them, boolean coworkers, Collection<Colonist> present,
                            RandomGenerator rng) {}

    /** The interaction this choice starts, or null if it doesn't want to happen. */
    private interface Choice extends Function<Situation, InteractAction> {}

    private static final List<Choice> CHOICES = List.of(
            // Attracted and single: sometimes a flirt
            s -> FlirtAction.wantsToFlirt(s.me(), s.them(), s.rng()) ? new FlirtAction(s.me(), s.them()) : null,
            // Disliking them: sometimes an argument
            s -> ArgueAction.wantsToArgue(s.me(), s.them(), s.rng()) ? new ArgueAction(s.me(), s.them()) : null,
            // Feeling strongly about someone who isn't here: sometimes gossip about them
            GossipAction::tryStart,
            // Sometimes a joke, more often the funnier they are
            s -> JokeAction.wantsToJoke(s.me(), s.rng()) ? new JokeAction(s.me(), s.them()) : null,
            // Both in their shared workplace: talk shop
            s -> s.coworkers() ? new CoworkerInteract(s.me(), s.them()) : null,
            // Otherwise small talk
            s -> new ChitChatAction(s.me(), s.them()));

    private InteractionChooser() {}

    /**
     * The shortest cooldown any interaction this pair could have: the fallback (shop talk for coworkers, else a chat),
     * since every other choice waits at least as long. Before this has passed, no choice can be claimed.
     */
    public static int shortestCooldown(boolean coworkers) {
        return coworkers ? CoworkerInteract.COOLDOWN : ChitChatAction.COOLDOWN;
    }

    public static InteractAction choose(Situation situation) {
        for (Choice c : CHOICES) {
            InteractAction action = c.apply(situation);
            if (action != null) return action;
        }
        throw new IllegalStateException("the last choice always wants to");
    }
}
