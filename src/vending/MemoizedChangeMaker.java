package vending;

import java.util.Arrays;

/**
 * Dynamic programming change making - top-down MEMOIZATION (Lecture Week 12).
 *
 * Same recurrence as the tabulation version, but solved recursively.
 * Every sub-problem result is cached in memo[] (-1 means "don't know yet",
 * exactly like the Fibonacci example in the lecture), so each amount
 * 0..n is solved only once.
 *
 *   MinCoins(x)
 *   {
 *       if x == 0 return 0
 *       if memo[x] != -1 return memo[x]          // already solved
 *       best = INF
 *       for i = 0 to k-1
 *           if coin[i] <= x then best = min(best, 1 + MinCoins(x - coin[i]))
 *       memo[x] = best
 *       return best
 *   }
 *
 * Time  : O(n * k) - each of the n sub-problems loops over k coins once.
 * Space : O(n) for the memo table + O(n / smallestCoin) recursion stack.
 *
 * Because the recursion can be thousands of calls deep, it runs inside a
 * thread with a large stack.
 */
public class MemoizedChangeMaker extends ChangeMaker {

    private static final int INF = Integer.MAX_VALUE;
    private static final long STACK_SIZE = 512L * 1024 * 1024; // 512 MB

    private int[] memo;
    private int[] choice;

    public MemoizedChangeMaker(CoinSystem system) {
        super(system);
    }

    @Override
    protected boolean solve(final int amount, int[] counts) {
        memo = new int[amount + 1];
        choice = new int[amount + 1];
        Arrays.fill(memo, -1);
        Arrays.fill(choice, -1);

        final int[] answer = new int[1];
        final RuntimeException[] failure = new RuntimeException[1];
        Thread worker = new Thread(null, new Runnable() {
            public void run() {
                try {
                    answer[0] = minCoins(amount);
                } catch (StackOverflowError e) {
                    failure[0] = new IllegalStateException(
                            "Amount too large for the recursive version: " + amount);
                }
            }
        }, "memo-dp", STACK_SIZE);
        worker.start();
        try {
            worker.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
        if (failure[0] != null) {
            throw failure[0];
        }
        if (answer[0] == INF) {
            return false;
        }
        int x = amount;
        while (x > 0) {
            counts[choice[x]]++;
            x -= system.getCoin(choice[x]);
        }
        return true;
    }

    private int minCoins(int x) {
        if (x == 0) {
            return 0;
        }
        if (memo[x] != -1) {
            return memo[x];
        }
        int best = INF;
        for (int i = 0; i < system.size(); i++) {
            operations++;
            int c = system.getCoin(i);
            if (c <= x) {
                int sub = minCoins(x - c);
                if (sub != INF && sub + 1 < best) {
                    best = sub + 1;
                    choice[x] = i;
                }
            }
        }
        memo[x] = best;
        return best;
    }

    @Override
    public String getName() {
        return "DP (memoized)";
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
