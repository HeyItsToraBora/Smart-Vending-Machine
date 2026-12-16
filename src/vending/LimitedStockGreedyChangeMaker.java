package vending;

/**
 * Greedy with a limited stock: take the largest coin first, but never more
 * coins of a type than the machine holds.
 *
 *   for i = k-1 down to 0
 *       take      = min(stock[i], remaining / coin[i])
 *       remaining = remaining - take * coin[i]
 *
 * Time O(k), space O(k). With limited stock greedy goes wrong much more
 * often, even for coin systems where it is normally optimal: using up the
 * big coins first can leave an amount the small coins can no longer make.
 * It is shown only for comparison; the machine uses LimitedStockDPChangeMaker.
 */
public class LimitedStockGreedyChangeMaker extends ChangeMaker {

    private final CoinStock stock;

    public LimitedStockGreedyChangeMaker(CoinStock stock) {
        super(stock.getSystem());
        this.stock = stock;
    }

    @Override
    protected boolean solve(int amount, int[] counts) {
        int remaining = amount;
        for (int i = system.size() - 1; i >= 0; i--) {
            operations++;
            int coin = system.getCoin(i);
            int take = Math.min(stock.getAvailable(i), remaining / coin);
            counts[i] = take;
            remaining -= take * coin;
        }
        return remaining == 0;
    }

    @Override
    public String getName() {
        return "Greedy (limited)";
    }

    @Override
    public String getTimeComplexity() {
        return "O(k)";
    }

    @Override
    public String getSpaceComplexity() {
        return "O(k)";
    }
}
