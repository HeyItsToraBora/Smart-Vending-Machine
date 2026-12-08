package vending;

import java.util.Arrays;

/**
 * A set of coin denominations (in piasters).
 *
 * The coins are always kept sorted in ascending order with no duplicates,
 * so every algorithm can rely on that order.
 */
public class CoinSystem {

    /** Default coin system of the machine: 0.25, 0.50, 1, 5, 10, 20 EGP. */
    public static final int[] DEFAULT_COINS = {25, 50, 100, 500, 1000, 2000};

    private final int[] coins;

    /** Default constructor: uses the default Egyptian coin system. */
    public CoinSystem() {
        this(DEFAULT_COINS);
    }

    /** Parameterized constructor: any set of positive coin values. */
    public CoinSystem(int... values) {
        if (values == null || values.length == 0) {
            throw new IllegalArgumentException("A coin system needs at least one coin.");
        }
        int[] sorted = values.clone();
        Arrays.sort(sorted);
        if (sorted[0] <= 0) {
            throw new IllegalArgumentException("Coin values must be positive.");
        }
        // remove duplicates
        int unique = 1;
        for (int i = 1; i < sorted.length; i++) {
            if (sorted[i] != sorted[unique - 1]) {
                sorted[unique++] = sorted[i];
            }
        }
        this.coins = Arrays.copyOf(sorted, unique);
    }

    /** Returns a copy, so nobody outside can change the coins (encapsulation). */
    public int[] getCoins() {
        return coins.clone();
    }

    public int getCoin(int index) {
        return coins[index];
    }

    /** k = number of coin types. */
    public int size() {
        return coins.length;
    }

    public int smallest() {
        return coins[0];
    }

    public int largest() {
        return coins[coins.length - 1];
    }

    /** Greatest common divisor of all coins: only multiples of it can be paid. */
    public int gcd() {
        int g = coins[0];
        for (int c : coins) {
            g = gcd(g, c);
        }
        return g;
    }

    private static int gcd(int a, int b) {
        while (b != 0) {
            int t = a % b;
            a = b;
            b = t;
        }
        return a;
    }

    /** Parses text such as "25, 50, 100" or "25 50 100". */
    public static CoinSystem parse(String text) {
        String[] parts = text.trim().split("[,\\s]+");
        int[] values = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            values[i] = Integer.parseInt(parts[i]);
        }
        return new CoinSystem(values);
    }

    @Override
    public String toString() {
        return Arrays.toString(coins);
    }
}
