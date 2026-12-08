package vending;

/**
 * The answer produced by a change-making algorithm:
 * how many coins of each type to return, plus statistics.
 */
public class ChangeResult {

    private final String algorithmName;
    private final int amount;
    private final int[] coins;     // denominations (ascending)
    private final int[] counts;    // counts[i] = number of coins[i] returned
    private final boolean found;   // false = the algorithm could not return this amount
    private final long operations; // how many times the dominant statement ran
    private final long elapsedNanos;

    public ChangeResult(String algorithmName, int amount, int[] coins, int[] counts,
                        boolean found, long operations, long elapsedNanos) {
        this.algorithmName = algorithmName;
        this.amount = amount;
        this.coins = coins.clone();
        this.counts = counts.clone();
        this.found = found;
        this.operations = operations;
        this.elapsedNanos = elapsedNanos;
    }

    public String getAlgorithmName() {
        return algorithmName;
    }

    public int getAmount() {
        return amount;
    }

    public boolean isFound() {
        return found;
    }

    public long getOperations() {
        return operations;
    }

    public long getElapsedNanos() {
        return elapsedNanos;
    }

    public int getCount(int coinIndex) {
        return counts[coinIndex];
    }

    public int[] getCounts() {
        return counts.clone();
    }

    /** Total number of coins returned (the value we want to minimize). */
    public int totalCoins() {
        if (!found) {
            return -1;
        }
        int total = 0;
        for (int c : counts) {
            total += c;
        }
        return total;
    }

    /** Sum of the returned coins; must equal the amount when found. */
    public int totalValue() {
        int sum = 0;
        for (int i = 0; i < coins.length; i++) {
            sum += coins[i] * counts[i];
        }
        return sum;
    }

    /** e.g. "2 x 500 + 1 x 25" (largest coins first). */
    public String breakdown() {
        if (!found) {
            return "NO SOLUTION";
        }
        if (amount == 0) {
            return "no change";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = coins.length - 1; i >= 0; i--) {
            if (counts[i] > 0) {
                if (sb.length() > 0) {
                    sb.append(" + ");
                }
                sb.append(counts[i]).append(" x ").append(coins[i]);
            }
        }
        return sb.toString();
    }

    @Override
    public String toString() {
        if (!found) {
            return String.format("%-16s amount=%d -> NO SOLUTION (ops=%d)",
                    algorithmName, amount, operations);
        }
        return String.format("%-16s amount=%d -> %d coins: %s (ops=%d)",
                algorithmName, amount, totalCoins(), breakdown(), operations);
    }
}
