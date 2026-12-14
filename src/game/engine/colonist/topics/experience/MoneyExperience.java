package game.engine.colonist.topics.experience;

/** Money. Wakes desires waiting on funds; no topic or opinion change yet. */
public sealed interface MoneyExperience extends Experience {

    /** Their wallet's balance changed. Raised by the wallet's change listener, from any thread. */
    record WalletChanged() implements MoneyExperience {}
}
