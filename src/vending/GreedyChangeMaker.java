package vending;

/**
 * Greedy change making (Lecture 10, "Greedy Technique").
 *
 * Following the lecture's Greedy(P) template:
 *   1) Candidate set : the coin types, largest first.
 *   2) Feasibility   : a coin is feasible if it is not larger than the remaining amount.
 *   3) Selection     : always take the largest feasible coin (locally optimal choice),
 *                      as many times as it fits.
 *
 *   Greedy(amount)
 *   {
 *       remaining = amount
 *       for i = k-1 down to 0                 // largest coin first
 *           if coin[i] <= remaining then      // feasible?
 *               count[i]  = remaining / coin[i]
 *               remaining = remaining - count[i] * coin[i]
 *       if remaining == 0 then return count
 *       else return "no solution"
 *   }
 *
 * Time  : O(k)  - one pass over the k coin types (the division replaces
 *                 the inner "take one coin at a time" loop).
 * Space : O(k)  - only the count array.
 *
 * Fast, but NOT always correct: it can return more coins than needed, or
 * even fail to find any answer although one exists (see CounterExampleFinder).
 */
public class GreedyChangeMaker extends ChangeMaker {

    public GreedyChangeMaker(CoinSystem system) {
        super(system);
    }

    @Override
    protected boolean solve(int amount, int[] counts) {
        int remaining = amount;
        for (int i = system.size() - 1; i >= 0; i--) {
            operations++;                               // dominant statement
            int coin = system.getCoin(i);
            if (coin <= remaining) {                    // feasibility check
                counts[i] = remaining / coin;           // locally optimal choice
                remaining -= counts[i] * coin;
            }
        }
        return remaining == 0;
    }

    @Override
    public String getName() {
        return "Greedy";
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
