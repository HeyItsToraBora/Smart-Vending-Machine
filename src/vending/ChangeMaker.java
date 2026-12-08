package vending;

/**
 * Abstract base class for every change-making algorithm.
 *
 * Abstraction + polymorphism: the vending machine only knows it has a
 * ChangeMaker; it does not care whether it is greedy or dynamic programming.
 */
public abstract class ChangeMaker {

    protected final CoinSystem system;
    /** Counter of the dominant statement (like in the analysis sheets). */
    protected long operations;

    protected ChangeMaker(CoinSystem system) {
        if (system == null) {
            throw new IllegalArgumentException("Coin system is required.");
        }
        this.system = system;
    }

    public CoinSystem getSystem() {
        return system;
    }

    /** Returns the change for the given amount (in piasters). */
    public final ChangeResult makeChange(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Amount cannot be negative: " + amount);
        }
        operations = 0;
        long start = System.nanoTime();
        int[] counts = new int[system.size()];
        boolean found = solve(amount, counts);
        long elapsed = System.nanoTime() - start;
        if (!found) {
            counts = new int[system.size()];
        }
        return new ChangeResult(getName(), amount, system.getCoins(), counts,
                found, operations, elapsed);
    }

    /**
     * Fills counts[i] with the number of coins of type i.
     * @return true if the amount can be returned, false otherwise.
     */
    protected abstract boolean solve(int amount, int[] counts);

    public abstract String getName();

    /** Theoretical time complexity, for the report. */
    public abstract String getTimeComplexity();

    public abstract String getSpaceComplexity();
}
