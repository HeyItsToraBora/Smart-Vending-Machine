package vending;

/**
 * Compares greedy against DP to decide whether a coin system can trust greedy.
 *
 * A coin system is called "canonical" if greedy is optimal for EVERY amount.
 *
 * How we can PROVE it (not just test some amounts):
 *   Kozen & Zaks (1994): for a coin system 1 = c1 < c2 < ... < ck, if greedy is
 *   not optimal then the SMALLEST counterexample x lies in
 *        c3 + 1 < x < c(k-1) + ck.
 *   So checking every amount below c(k-1) + ck is enough to prove the system is
 *   canonical.
 *
 *   Our coins have no 1-piaster coin, but every coin is a multiple of
 *   g = gcd(coins). Dividing all coins by g gives an equivalent system; if that
 *   system contains 1, the theorem applies. Amounts that are not multiples of g
 *   cannot be paid by ANY algorithm, so they are not counterexamples.
 *
 * One DP table up to the limit gives the optimum for all amounts at once
 * (O(limit * k)), and greedy is O(k) per amount, so the whole check is
 * O(limit * k).
 */
public class CounterExampleFinder {

    /** Result of comparing greedy and DP on one amount. */
    public static class Mismatch {
        private final int amount;
        private final ChangeResult greedy;
        private final ChangeResult optimal;

        public Mismatch(int amount, ChangeResult greedy, ChangeResult optimal) {
            this.amount = amount;
            this.greedy = greedy;
            this.optimal = optimal;
        }

        public int getAmount() {
            return amount;
        }

        public ChangeResult getGreedy() {
            return greedy;
        }

        public ChangeResult getOptimal() {
            return optimal;
        }

        /** "greedy failed" = greedy found nothing although DP found an answer. */
        public boolean greedyFailedCompletely() {
            return !greedy.isFound();
        }

        @Override
        public String toString() {
            return "Amount " + amount + ":\n"
                    + "   " + greedy + "\n"
                    + "   " + optimal;
        }
    }

    private final CoinSystem system;
    private final GreedyChangeMaker greedy;
    private final DPChangeMaker dp;

    public CounterExampleFinder(CoinSystem system) {
        this.system = system;
        this.greedy = new GreedyChangeMaker(system);
        this.dp = new DPChangeMaker(system);
    }

    /**
     * Returns the smallest amount in 1..limit where greedy is worse than DP
     * (more coins, or no answer at all), or null if there is none.
     */
    public Mismatch findSmallest(int limit) {
        dp.makeChange(limit);                 // one table for every amount 0..limit
        int[] best = dp.getMinCoinsTable();
        for (int x = 1; x <= limit; x++) {
            if (best[x] == DPChangeMaker.INF) {
                continue;                     // nobody can pay x
            }
            ChangeResult g = greedy.makeChange(x);
            if (!g.isFound() || g.totalCoins() > best[x]) {
                return new Mismatch(x, g, dp.makeChange(x));
            }
        }
        return null;
    }

    /** Upper bound from Kozen & Zaks (in piasters): c(k-1) + ck. */
    public int proofBound() {
        int k = system.size();
        if (k == 1) {
            return system.largest();
        }
        return system.getCoin(k - 2) + system.getCoin(k - 1);
    }

    /** True if the scaled system (coins / gcd) contains the coin 1, so the theorem applies. */
    public boolean theoremApplies() {
        return system.smallest() == system.gcd();
    }

    /** Full report used by the menu. */
    public String report() {
        StringBuilder sb = new StringBuilder();
        sb.append("Coin system: ").append(system).append('\n');
        int g = system.gcd();
        sb.append("gcd of coins = ").append(g)
          .append(" -> only multiples of ").append(g).append(" can be returned.\n");

        if (theoremApplies()) {
            int bound = proofBound();
            sb.append("Kozen-Zaks bound: smallest counterexample (if any) is below ")
              .append(bound).append(".\n");
            Mismatch m = findSmallest(bound);
            if (m == null) {
                sb.append("Checked every amount 1..").append(bound)
                  .append(": greedy == DP everywhere.\n")
                  .append("=> PROVED: this system is CANONICAL, greedy is optimal for ALL amounts.\n");
            } else {
                sb.append("=> NOT canonical. Smallest counterexample:\n").append(m).append('\n');
            }
        } else {
            int limit = Math.max(10 * system.largest(), 10000);
            sb.append("The smallest coin (").append(system.smallest())
              .append(") is not the gcd, so after scaling there is no 1-coin;\n")
              .append("the theorem does not apply - checking amounts 1..").append(limit).append(".\n");
            Mismatch m = findSmallest(limit);
            if (m == null) {
                sb.append("No counterexample found up to ").append(limit).append(".\n");
            } else {
                sb.append("=> Greedy is NOT safe. Smallest counterexample:\n").append(m).append('\n');
                if (m.greedyFailedCompletely()) {
                    sb.append("   (greedy got stuck and returned NO change, although change exists!)\n");
                }
            }
        }
        return sb.toString();
    }
}
