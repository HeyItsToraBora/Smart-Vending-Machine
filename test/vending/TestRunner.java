package vending;

/**
 * Simple tests without any library (run: java -cp out vending.TestRunner).
 */
public class TestRunner {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        testGreedyDefault();
        testDPMatchesBruteForce();
        testReconstructionIsValid();
        testDefaultSystemIsCanonical();
        testCounterExamples();
        testUnreachableAmounts();
        testMemoAndNaiveAgreeWithTabulation();
        testVendingMachine();
        testCoinSystem();
        testLimitedStockMatchesBruteForce();
        testLimitedStockMachine();
        testLimitedGreedy();
        testStepListener();

        System.out.println();
        System.out.println("Passed: " + passed + "   Failed: " + failed);
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void check(boolean condition, String name) {
        if (condition) {
            passed++;
        } else {
            failed++;
            System.out.println("FAIL: " + name);
        }
    }

    private static void testGreedyDefault() {
        GreedyChangeMaker g = new GreedyChangeMaker(new CoinSystem());
        ChangeResult r = g.makeChange(3775);   // 20 + 10 + 5 + 2*1 + 0.5 + 0.25
        check(r.isFound() && r.totalCoins() == 7, "greedy 3775 -> 7 coins");
        check(r.breakdown().equals("1 x 2000 + 1 x 1000 + 1 x 500 + 2 x 100 + 1 x 50 + 1 x 25"),
                "greedy 3775 breakdown: " + r.breakdown());
        check(g.makeChange(0).totalCoins() == 0, "zero change");
        check(g.makeChange(10).getOperations() == 6, "greedy does k = 6 steps");
    }

    /** Exhaustive search for tiny amounts: try every combination. */
    private static int bruteForce(int[] coins, int amount, int index) {
        if (amount == 0) {
            return 0;
        }
        if (index < 0) {
            return Integer.MAX_VALUE;
        }
        int best = Integer.MAX_VALUE;
        for (int use = 0; use * coins[index] <= amount; use++) {
            int rest = bruteForce(coins, amount - use * coins[index], index - 1);
            if (rest != Integer.MAX_VALUE) {
                best = Math.min(best, rest + use);
            }
        }
        return best;
    }

    private static void testDPMatchesBruteForce() {
        int[][] systems = {{25, 50, 100, 500, 1000, 2000}, {25, 100, 125}, {1, 3, 4}, {200, 500}, {7, 11, 13}};
        boolean ok = true;
        for (int[] coins : systems) {
            CoinSystem cs = new CoinSystem(coins);
            DPChangeMaker dp = new DPChangeMaker(cs);
            int[] sorted = cs.getCoins();
            for (int x = 0; x <= 1500; x++) {
                int expected = bruteForce(sorted, x, sorted.length - 1);
                ChangeResult r = dp.makeChange(x);
                int got = r.isFound() ? r.totalCoins() : Integer.MAX_VALUE;
                if (expected != got) {
                    ok = false;
                    System.out.println("  mismatch " + cs + " x=" + x + " expected " + expected + " got " + got);
                }
            }
        }
        check(ok, "DP equals brute force on 5 coin systems, amounts 0..1500");
    }

    private static void testReconstructionIsValid() {
        DPChangeMaker dp = new DPChangeMaker(new CoinSystem(25, 100, 125));
        boolean ok = true;
        for (int x = 0; x <= 5000; x += 25) {
            ChangeResult r = dp.makeChange(x);
            if (!r.isFound() || r.totalValue() != x) {
                ok = false;
            }
        }
        check(ok, "reconstructed coins always sum to the amount");
        ChangeResult r = dp.makeChange(1000);
        check(r.getOperations() == 1000L * 3, "DP does exactly n*k checks");
    }

    private static void testDefaultSystemIsCanonical() {
        CounterExampleFinder f = new CounterExampleFinder(new CoinSystem());
        check(f.theoremApplies(), "theorem applies to default coins (gcd 25 = smallest)");
        check(f.findSmallest(f.proofBound()) == null, "default coins: no counterexample below bound");
        check(f.findSmallest(100000) == null, "default coins: no counterexample up to 100000");
    }

    private static void testCounterExamples() {
        CounterExampleFinder.Mismatch m = new CounterExampleFinder(new CoinSystem(25, 100, 125)).findSmallest(10000);
        check(m != null && m.getAmount() == 200, "{25,100,125}: smallest counterexample is 200");
        check(m != null && m.getGreedy().totalCoins() == 4 && m.getOptimal().totalCoins() == 2,
                "{25,100,125}: greedy 4 coins vs DP 2 coins");

        CounterExampleFinder.Mismatch m2 = new CounterExampleFinder(new CoinSystem(200, 500)).findSmallest(10000);
        check(m2 != null && m2.getAmount() == 600 && m2.greedyFailedCompletely(),
                "{200,500}: greedy fails completely at 600");

        CounterExampleFinder.Mismatch m3 = new CounterExampleFinder(new CoinSystem(1, 3, 4)).findSmallest(100);
        check(m3 != null && m3.getAmount() == 6, "{1,3,4}: smallest counterexample is 6");
    }

    private static void testUnreachableAmounts() {
        CoinSystem cs = new CoinSystem();
        check(!new DPChangeMaker(cs).makeChange(30).isFound(), "30 piasters impossible with DP");
        check(!new GreedyChangeMaker(cs).makeChange(30).isFound(), "30 piasters impossible with greedy");
    }

    private static void testMemoAndNaiveAgreeWithTabulation() {
        CoinSystem cs = new CoinSystem(25, 100, 125);
        DPChangeMaker dp = new DPChangeMaker(cs);
        MemoizedChangeMaker memo = new MemoizedChangeMaker(cs);
        NaiveRecursiveChangeMaker naive = new NaiveRecursiveChangeMaker(cs);
        boolean ok = true;
        for (int x = 0; x <= 600; x += 25) {
            int a = dp.makeChange(x).totalCoins();
            int b = memo.makeChange(x).totalCoins();
            ChangeResult c = naive.makeChange(x);
            if (a != b || a != c.totalCoins() || c.totalValue() != x) {
                ok = false;
            }
        }
        check(ok, "memoized and naive recursion agree with tabulation");
        ChangeResult big = new MemoizedChangeMaker(new CoinSystem()).makeChange(500000);
        check(big.isFound() && big.totalCoins() == 250, "memoized handles deep recursion (500000)");
    }

    private static void testVendingMachine() {
        VendingMachine vm = new VendingMachine();
        ChangeResult r = vm.sell(750, 2000);
        check(r.getAmount() == 1250 && r.totalCoins() == 4, "sell: 12.50 EGP change in 4 coins");
        boolean thrown = false;
        try {
            vm.sell(1000, 500);
        } catch (IllegalArgumentException e) {
            thrown = true;
        }
        check(thrown, "sell rejects insufficient payment");
    }

    /** Fewest coins using at most stock[i] coins of type i, by trying every combination. */
    private static int bruteLimited(int[] coins, int[] stock, int amount, int index) {
        if (amount == 0) {
            return 0;
        }
        if (index < 0) {
            return Integer.MAX_VALUE;
        }
        int best = Integer.MAX_VALUE;
        for (int use = 0; use <= stock[index] && use * coins[index] <= amount; use++) {
            int rest = bruteLimited(coins, stock, amount - use * coins[index], index - 1);
            if (rest != Integer.MAX_VALUE) {
                best = Math.min(best, rest + use);
            }
        }
        return best;
    }

    private static void testLimitedStockMatchesBruteForce() {
        int[][] systems = {{25, 50, 100, 500, 1000, 2000}, {25, 100, 125}, {200, 500}, {1, 3, 4}};
        java.util.Random rnd = new java.util.Random(42);
        boolean ok = true;
        boolean neverOverStock = true;
        for (int[] coins : systems) {
            CoinSystem cs = new CoinSystem(coins);
            for (int trial = 0; trial < 30; trial++) {
                int[] counts = new int[cs.size()];
                for (int i = 0; i < counts.length; i++) {
                    counts[i] = rnd.nextInt(5);
                }
                CoinStock stock = new CoinStock(cs, counts);
                LimitedStockDPChangeMaker dp = new LimitedStockDPChangeMaker(stock);
                int max = (int) Math.min(stock.totalValue() + 100, 4000);
                for (int x = 0; x <= max; x += (cs.gcd() > 1 ? cs.gcd() : 1)) {
                    int expected = bruteLimited(cs.getCoins(), counts, x, cs.size() - 1);
                    ChangeResult r = dp.makeChange(x);
                    int got = r.isFound() ? r.totalCoins() : Integer.MAX_VALUE;
                    if (expected != got || (r.isFound() && r.totalValue() != x)) {
                        ok = false;
                        System.out.println("  limited mismatch " + cs + " stock " + stock + " x=" + x
                                + " expected " + expected + " got " + got);
                    }
                    for (int i = 0; i < cs.size(); i++) {
                        if (r.getCount(i) > counts[i]) {
                            neverOverStock = false;
                        }
                    }
                }
            }
        }
        check(ok, "limited-stock DP equals brute force (4 systems x 30 random stocks)");
        check(neverOverStock, "limited-stock DP never uses more coins than in stock");
    }

    private static void testLimitedStockMachine() {
        CoinSystem cs = new CoinSystem();
        CoinStock stock = new CoinStock(cs, 3, 1, 4, 2, 1, 0);
        VendingMachine vm = new VendingMachine(stock);
        ChangeResult r1 = vm.sell(750, 2000);               // 1250 = 1000 + 100 + 100 + 50
        check(r1.isFound() && r1.totalCoins() == 4, "limited machine: 12.50 EGP in 4 coins");
        check(stock.getAvailable(4) == 0 && stock.getAvailable(1) == 0 && stock.getAvailable(2) == 2,
                "limited machine: coins taken out of stock");
        ChangeResult r2 = vm.sell(1250, 2000);              // 750 = 500 + 100 + 100 + 25 + 25
        check(r2.isFound() && r2.totalCoins() == 5, "limited machine: 7.50 EGP in 5 coins with what is left");
        vm.sell(500, 1000);                                  // 500 = 500
        long before = stock.totalValue();
        ChangeResult r4 = vm.sell(350, 500);                 // 150, but only one 25 left
        check(!r4.isFound() && VendingMachine.message(r4).equals("EXACT CHANGE ONLY"),
                "limited machine: EXACT CHANGE ONLY when stock is not enough");
        check(stock.totalValue() == before, "failed sale does not change the stock");
        check(vm.sell(500, 500).isFound(), "exact payment still works with empty tubes");
    }

    private static void testLimitedGreedy() {
        CoinSystem cs = new CoinSystem(200, 500);
        CoinStock stock = new CoinStock(cs, 3, 1);
        check(!new LimitedStockGreedyChangeMaker(stock).makeChange(600).isFound()
                        && new LimitedStockDPChangeMaker(stock).makeChange(600).totalCoins() == 3,
                "{200,500}: limited greedy stuck at 600, limited DP uses 3 x 200");

        // each default coin divides the next one, so limited greedy should still be optimal there
        CoinSystem def = new CoinSystem();
        java.util.Random rnd = new java.util.Random(7);
        boolean ok = true;
        for (int trial = 0; trial < 200 && ok; trial++) {
            int[] counts = new int[def.size()];
            for (int i = 0; i < counts.length; i++) {
                counts[i] = rnd.nextInt(6);
            }
            CoinStock st = new CoinStock(def, counts);
            LimitedStockGreedyChangeMaker g = new LimitedStockGreedyChangeMaker(st);
            LimitedStockDPChangeMaker d = new LimitedStockDPChangeMaker(st);
            for (int x = 0; x <= st.totalValue() && ok; x += 25) {
                ChangeResult a = g.makeChange(x);
                ChangeResult b = d.makeChange(x);
                if (a.isFound() != b.isFound() || (a.isFound() && a.totalCoins() != b.totalCoins())) {
                    ok = false;
                    System.out.println("  default limited greedy differs: stock " + st + " x=" + x);
                }
            }
        }
        check(ok, "default coins: limited greedy equals limited DP on 200 random stocks");

        CoinSystem odd = new CoinSystem(25, 100, 125);
        CoinStock st = new CoinStock(odd, 3, 2, 1);
        ChangeResult a = new LimitedStockGreedyChangeMaker(st).makeChange(200);
        ChangeResult b = new LimitedStockDPChangeMaker(st).makeChange(200);
        check(a.totalCoins() == 4 && b.totalCoins() == 2, "{25,100,125}: limited greedy 4 coins vs DP 2");
    }

    private static void testStepListener() {
        final CoinSystem cs = new CoinSystem();
        final int[] checks = {0};
        final int[] lastValue = new int[176];
        DPChangeMaker dp = new DPChangeMaker(cs);
        dp.setStepListener(new DPChangeMaker.StepListener() {
            public void onCheck(int x, int coinIndex, int coin, int candidate, int before, boolean improved) {
                checks[0]++;
            }

            public void onCellDone(int x, int minCoins, int lastCoinIndex) {
                lastValue[x] = minCoins;
            }
        });
        dp.makeChange(175);
        int[] table = dp.getMinCoinsTable();
        boolean same = true;
        for (int x = 1; x <= 175; x++) {
            if (lastValue[x] != table[x]) {
                same = false;
            }
        }
        check(checks[0] == 175 * 6, "step listener sees every one of the n*k checks");
        check(same, "step listener reports the same final values as the table");
    }

    private static void testCoinSystem() {
        CoinSystem cs = CoinSystem.parse("100, 25 50 25");
        check(cs.size() == 3 && cs.getCoin(0) == 25 && cs.largest() == 100, "parse sorts and removes duplicates");
        boolean thrown = false;
        try {
            new CoinSystem(0, 5);
        } catch (IllegalArgumentException e) {
            thrown = true;
        }
        check(thrown, "rejects non-positive coins");
        check(new CoinSystem().gcd() == 25, "gcd of default coins is 25");
    }
}
