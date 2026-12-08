package vending;

/**
 * Plain recursion WITHOUT dynamic programming (like "Solution 1" for
 * Fibonacci in the lecture). It recomputes the same sub-problems again
 * and again (overlapping sub-problems), so the number of calls grows
 * exponentially:  T(n) = T(n - c1) + T(n - c2) + ... + T(n - ck) + O(k).
 *
 * Only used for SMALL amounts, to show why memoization/tabulation is needed.
 * It stops after MAX_CALLS calls and reports that it gave up.
 */
public class NaiveRecursiveChangeMaker extends ChangeMaker {

    private static final int INF = Integer.MAX_VALUE;
    public static final long MAX_CALLS = 200_000_000L;

    private long calls;
    private boolean gaveUp;

    public NaiveRecursiveChangeMaker(CoinSystem system) {
        super(system);
    }

    @Override
    protected boolean solve(int amount, int[] counts) {
        calls = 0;
        gaveUp = false;
        int best = minCoins(amount);
        if (gaveUp || best == INF) {
            return false;
        }
        long callsForValue = operations;   // report only the cost of computing the value
        // reconstruct by re-asking which coin leads to best - 1
        int x = amount;
        while (x > 0 && !gaveUp) {
            for (int i = system.size() - 1; i >= 0; i--) {
                int c = system.getCoin(i);
                if (c <= x) {
                    int sub = minCoins(x - c);
                    if (sub != INF && sub + 1 == best) {
                        counts[i]++;
                        x -= c;
                        best = sub;
                        break;
                    }
                }
            }
        }
        operations = callsForValue;
        return !gaveUp;
    }

    private int minCoins(int x) {
        calls++;
        operations++;
        if (calls > MAX_CALLS) {
            gaveUp = true;
            return INF;
        }
        if (x == 0) {
            return 0;
        }
        int best = INF;
        for (int i = 0; i < system.size() && !gaveUp; i++) {
            int c = system.getCoin(i);
            if (c <= x) {
                int sub = minCoins(x - c);
                if (sub != INF && sub + 1 < best) {
                    best = sub + 1;
                }
            }
        }
        return best;
    }

    /** True if the last run hit the MAX_CALLS limit. */
    public boolean gaveUp() {
        return gaveUp;
    }

    @Override
    public String getName() {
        return "Naive recursion";
    }

    @Override
    public String getTimeComplexity() {
        return "O(k^(n/c_min)) - exponential";
    }

    @Override
    public String getSpaceComplexity() {
        return "O(n / c_min) recursion stack";
    }
}
