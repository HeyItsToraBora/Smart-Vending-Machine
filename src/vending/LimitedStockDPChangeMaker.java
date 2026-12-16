package vending;

/**
 * Dynamic programming change making when the machine has a LIMITED number of
 * each coin (bounded change making). It never uses more coins than are in stock.
 *
 * With unlimited coins one table minCoins[x] was enough. Now we must also
 * remember which coin types were already used, so the table gets a second
 * dimension: the coin types considered so far.
 *
 * Let c_1 < c_2 < ... < c_k be the coins and s_i the number of c_i in stock.
 *
 *   minCoins[i][x] = fewest coins that make x using only the first i coin
 *                    types, with at most s_j coins of each type j.
 *
 *   minCoins[0][0] = 0
 *   minCoins[0][x] = INF                                         for x > 0
 *   minCoins[i][x] = MIN over j = 0 .. min(s_i, x / c_i) of
 *                        { j + minCoins[i-1][x - j * c_i] }
 *
 * j is "how many coins of type i do we use". Trying every j up to the stock
 * limit is what guarantees we never use more coins than we have.
 *
 * Reconstruction: used[i][x] stores the best j. Walk back from (k, n):
 *   x = n
 *   for i = k down to 1:  count[i] = used[i][x];  x = x - count[i] * c_i
 *
 * If minCoins[k][n] = INF the machine cannot pay the change with the coins it
 * has -> the vending machine shows "EXACT CHANGE ONLY".
 *
 * Time  : O(n * SUM_i (min(s_i, n / c_i) + 1))  <=  O(n * k * (s + 1)),
 *         where s is the largest stock of one coin type.
 * Space : O(n * k) for the two tables.
 */
public class LimitedStockDPChangeMaker extends ChangeMaker {

    public static final int INF = Integer.MAX_VALUE;
    private static final long MAX_CELLS = 30_000_000L;  // memory guard

    private final CoinStock stock;
    private int[][] minCoins;
    private int[][] used;

    public LimitedStockDPChangeMaker(CoinStock stock) {
        super(stock.getSystem());
        this.stock = stock;
    }

    public CoinStock getStock() {
        return stock;
    }

    @Override
    protected boolean solve(int amount, int[] counts) {
        minCoins = null;
        used = null;
        if (amount == 0) {
            return true;
        }
        if (amount > stock.totalValue()) {
            return false;                       // not enough money in the tubes at all
        }
        int k = system.size();
        if ((long) (k + 1) * (amount + 1) > MAX_CELLS) {
            throw new IllegalArgumentException("Amount too large for the limited-stock table.");
        }

        minCoins = new int[k + 1][amount + 1];
        used = new int[k + 1][amount + 1];
        for (int x = 1; x <= amount; x++) {
            minCoins[0][x] = INF;
        }

        for (int i = 1; i <= k; i++) {
            int c = system.getCoin(i - 1);
            int s = stock.getAvailable(i - 1);
            for (int x = 0; x <= amount; x++) {
                int best = INF;
                int bestJ = 0;
                int maxJ = Math.min(s, x / c);
                for (int j = 0; j <= maxJ; j++) {
                    operations++;                       // dominant statement
                    int rest = minCoins[i - 1][x - j * c];
                    if (rest != INF && rest + j < best) {
                        best = rest + j;
                        bestJ = j;
                    }
                }
                minCoins[i][x] = best;
                used[i][x] = bestJ;
            }
        }

        if (minCoins[k][amount] == INF) {
            return false;                               // EXACT CHANGE ONLY
        }

        int x = amount;
        for (int i = k; i >= 1; i--) {
            counts[i - 1] = used[i][x];
            x -= used[i][x] * system.getCoin(i - 1);
        }
        return true;
    }

    /** minCoins[i][x] of the last run (null when the run needed no table). */
    public int[][] getMinCoinsTable() {
        return minCoins;
    }

    /** used[i][x] = how many coins of type i the best answer for x used. */
    public int[][] getUsedTable() {
        return used;
    }

    @Override
    public String getName() {
        return "DP (limited)";
    }

    @Override
    public String getTimeComplexity() {
        return "O(n * k * s)";
    }

    @Override
    public String getSpaceComplexity() {
        return "O(n * k)";
    }
}
