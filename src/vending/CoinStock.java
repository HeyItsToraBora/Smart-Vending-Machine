package vending;

/**
 * How many coins of each type the machine currently holds (its coin tubes).
 *
 * available[i] is the number of coins of type system.getCoin(i).
 * Change can only be paid from these coins; the money a customer inserts
 * goes to the cash box and is not used for change.
 */
public class CoinStock {

    public static final int MAX_PER_COIN = 1000;

    private final CoinSystem system;
    private final int[] available;

    /** counts must be given in the same (ascending) order as the coin system. */
    public CoinStock(CoinSystem system, int... counts) {
        if (system == null) {
            throw new IllegalArgumentException("Coin system is required.");
        }
        if (counts == null || counts.length != system.size()) {
            throw new IllegalArgumentException("Give one stock count for each of the "
                    + system.size() + " coin types.");
        }
        for (int c : counts) {
            checkCount(c);
        }
        this.system = system;
        this.available = counts.clone();
    }

    /** Same number of coins for every type. */
    public static CoinStock uniform(CoinSystem system, int each) {
        int[] counts = new int[system.size()];
        for (int i = 0; i < counts.length; i++) {
            counts[i] = each;
        }
        return new CoinStock(system, counts);
    }

    private static void checkCount(int c) {
        if (c < 0 || c > MAX_PER_COIN) {
            throw new IllegalArgumentException("Stock per coin must be between 0 and " + MAX_PER_COIN + ".");
        }
    }

    public CoinSystem getSystem() {
        return system;
    }

    public int getAvailable(int coinIndex) {
        return available[coinIndex];
    }

    public int[] getAvailable() {
        return available.clone();
    }

    public void setAvailable(int coinIndex, int count) {
        checkCount(count);
        available[coinIndex] = count;
    }

    /** Total money in the tubes: the largest change the machine could ever give. */
    public long totalValue() {
        long sum = 0;
        for (int i = 0; i < available.length; i++) {
            sum += (long) available[i] * system.getCoin(i);
        }
        return sum;
    }

    /** Takes the coins of a successful change out of the tubes. */
    public void remove(ChangeResult change) {
        if (!change.isFound()) {
            return;
        }
        for (int i = 0; i < available.length; i++) {
            if (change.getCount(i) > available[i]) {
                throw new IllegalStateException("Not enough " + system.getCoin(i) + " coins in stock.");
            }
        }
        for (int i = 0; i < available.length; i++) {
            available[i] -= change.getCount(i);
        }
    }

    /** Fills every tube up to 'each' coins. */
    public void refill(int each) {
        checkCount(each);
        for (int i = 0; i < available.length; i++) {
            available[i] = Math.max(available[i], each);
        }
    }

    /** e.g. "25 x 10, 50 x 10, 100 x 3" */
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < available.length; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(system.getCoin(i)).append(" x ").append(available[i]);
        }
        return sb.toString();
    }
}
