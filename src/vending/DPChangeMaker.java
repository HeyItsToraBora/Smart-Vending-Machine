package vending;

/**
 * Dynamic programming change making - bottom-up TABULATION (Lecture Week 12).
 *
 * The four DP steps from the lecture:
 *
 * 1) Optimal substructure:
 *    If an optimal answer for amount x uses coin c as one of its coins, the
 *    remaining coins must be an optimal answer for x - c (otherwise we could
 *    replace them by fewer coins and improve the answer for x).
 *
 * 2) Recursive definition (n = amount, k = number of coin types):
 *
 *                 0                                        x = 0
 *    minCoins[x] =
 *                 MIN { 1 + minCoins[x - c_i] : c_i <= x }  x > 0
 *                 (infinity if no coin fits / nothing is reachable)
 *
 * 3) Compute the values bottom-up:  x = 1, 2, ..., n.
 *
 * 4) Construct the optimal solution from a second table, exactly like the
 *    "best situation" (split) table of Matrix Chain Multiplication:
 *        lastCoin[x] = index of the coin that achieved the minimum for x.
 *    Then walk back:  x = n; while x > 0: take coin lastCoin[x]; x -= that coin.
 *
 *   DPChange(n)
 *   {
 *       minCoins[0] = 0
 *       for x = 1 to n
 *           minCoins[x] = INF ; lastCoin[x] = -1
 *           for i = 0 to k-1
 *               if coin[i] <= x and minCoins[x - coin[i]] + 1 < minCoins[x] then
 *                   minCoins[x] = minCoins[x - coin[i]] + 1
 *                   lastCoin[x] = i
 *       // reconstruction
 *       x = n
 *       while x > 0
 *           count[lastCoin[x]]++
 *           x = x - coin[lastCoin[x]]
 *   }
 *
 * Time  : the inner statement runs exactly n * k times  ->  O(n * k)
 *         (reconstruction adds at most n / smallestCoin steps, which is O(n)).
 * Space : two tables of size n + 1  ->  O(n).
 *
 * Note: this is "pseudo-polynomial": n is the VALUE of the amount, not the
 * size of the input, so doubling the amount doubles the work.
 */
public class DPChangeMaker extends ChangeMaker {

    public static final int INF = Integer.MAX_VALUE;

    private int[] minCoins;  // value table
    private int[] lastCoin;  // "best choice" table used for reconstruction
    private StepListener listener;

    /**
     * Gets told about every step while the table is filled, so the GUI and
     * the console can show the table filling up step by step.
     */
    public interface StepListener {
        /**
         * One coin was tried for amount x.
         * @param candidate 1 + minCoins[x - coin], or INF if the coin is too big
         *                  or x - coin cannot be made
         * @param before    minCoins[x] before this step
         * @param improved  true if the candidate became the new minCoins[x]
         */
        void onCheck(int x, int coinIndex, int coin, int candidate, int before, boolean improved);

        /** All coins were tried for x: its final value is known. */
        void onCellDone(int x, int minCoins, int lastCoinIndex);
    }

    public void setStepListener(StepListener listener) {
        this.listener = listener;
    }

    public DPChangeMaker(CoinSystem system) {
        super(system);
    }

    @Override
    protected boolean solve(int amount, int[] counts) {
        int k = system.size();
        int[] coin = system.getCoins();

        minCoins = new int[amount + 1];
        lastCoin = new int[amount + 1];
        minCoins[0] = 0;
        lastCoin[0] = -1;

        // Step 3: fill the table bottom-up
        for (int x = 1; x <= amount; x++) {
            minCoins[x] = INF;
            lastCoin[x] = -1;
            for (int i = 0; i < k; i++) {
                operations++;                              // dominant statement (n*k times)
                int candidate = INF;                       // 1 + minCoins[x - coin], if possible
                if (coin[i] <= x && minCoins[x - coin[i]] != INF) {
                    candidate = minCoins[x - coin[i]] + 1;
                }
                int before = minCoins[x];
                boolean improved = candidate < before;
                if (improved) {
                    minCoins[x] = candidate;
                    lastCoin[x] = i;
                }
                if (listener != null) {
                    listener.onCheck(x, i, coin[i], candidate, before, improved);
                }
            }
            if (listener != null) {
                listener.onCellDone(x, minCoins[x], lastCoin[x]);
            }
        }

        if (minCoins[amount] == INF) {
            return false;                                  // amount cannot be paid at all
        }

        // Step 4: reconstruct the optimal solution (not only its value)
        int x = amount;
        while (x > 0) {
            int i = lastCoin[x];
            counts[i]++;
            x -= coin[i];
        }
        return true;
    }

    /** minCoins table of the last run (null before the first run). */
    public int[] getMinCoinsTable() {
        return minCoins == null ? null : minCoins.clone();
    }

    /** lastCoin table of the last run (coin index, -1 = none). */
    public int[] getLastCoinTable() {
        return lastCoin == null ? null : lastCoin.clone();
    }

    /**
     * Builds a printable trace of the DP tables for small amounts, showing
     * only rows that are multiples of the coins' gcd (others are unreachable).
     */
    public String tableToString(int amount) {
        if (minCoins == null || minCoins.length <= amount) {
            makeChange(amount);
        }
        int g = system.gcd();
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%8s | %10s | %10s | %s%n", "x", "minCoins", "lastCoin", "path back"));
        sb.append("---------+------------+------------+---------------------------\n");
        for (int x = 0; x <= amount; x += g) {
            String mc = minCoins[x] == INF ? "INF" : String.valueOf(minCoins[x]);
            String lc = lastCoin[x] < 0 ? "-" : String.valueOf(system.getCoin(lastCoin[x]));
            String path = lastCoin[x] < 0 ? "" : "x - " + lc + " = " + (x - system.getCoin(lastCoin[x]));
            sb.append(String.format("%8d | %10s | %10s | %s%n", x, mc, lc, path));
        }
        int skipped = amount - amount / g; // rows not printed
        if (g > 1) {
            sb.append("(rows that are not multiples of ").append(g)
              .append(" are INF and were hidden: ").append(skipped).append(" rows)\n");
        }
        return sb.toString();
    }

    @Override
    public String getName() {
        return "DP (tabulation)";
    }

    @Override
    public String getTimeComplexity() {
        return "O(n * k)";
    }

    @Override
    public String getSpaceComplexity() {
        return "O(n)";
    }
}
