package vending;

import java.io.File;
import java.util.Scanner;

/**
 * Smart Vending Machine - Greedy vs Dynamic Programming.
 *
 * Run with no arguments for the interactive menu, or:
 *   java -cp out vending.Main --demo              (prints every part of the project)
 *   java -cp out vending.Main --benchmark         (timing experiments, CSV in results/)
 *   java -cp out vending.Main --benchmark --quick (smaller, faster benchmark)
 *   java -cp out vending.Main --gui               (HTML/CSS interface in the browser)
 */
public class Main {

    private static final String[] SNACK_NAMES = {"Water", "Chips", "Juice", "Chocolate", "Croissant"};
    private static final int[] SNACK_PRICES = {500, 750, 1250, 1575, 2225}; // piasters

    /** Coin systems used to show that greedy is not always correct. */
    private static final int[][] COUNTER_SYSTEMS = {
            {25, 100, 125},   // a new 1.25 EGP coin is introduced
            {200, 500},       // the machine ran out of 25/50/100 coins
            {25, 100, 150, 500}     // a new 1.50 EGP coin
    };

    private static Scanner in = new Scanner(System.in);
    private static CoinSystem system = new CoinSystem();

    public static void main(String[] args) throws Exception {
        boolean quick = false;
        for (String a : args) {
            if (a.equals("--quick")) {
                quick = true;
            }
        }
        if (args.length > 0 && args[0].equals("--demo")) {
            runDemo();
            return;
        }
        if (args.length > 0 && args[0].equals("--gui")) {
            WebServer.launch(8080, true);
            return;                       // the server keeps running in its own threads
        }
        if (args.length > 0 && args[0].equals("--benchmark")) {
            new Benchmark(quick, new File("results")).runAll();
            return;
        }
        menu();
    }

    // ------------------------------------------------------------------ menu

    private static void menu() throws Exception {
        printBanner();
        while (true) {
            System.out.println();
            System.out.println("Current coin system: " + system);
            System.out.println(" 1) Buy a snack (price + payment -> change)");
            System.out.println(" 2) Make change for an amount (compare all algorithms)");
            System.out.println(" 3) Show the DP tables and the reconstruction");
            System.out.println(" 4) Counterexamples: when greedy is WRONG");
            System.out.println(" 5) Can the company trust greedy for the current coins? (proof)");
            System.out.println(" 6) Overlapping sub-problems: naive vs memoized vs tabulation");
            System.out.println(" 7) Run timing experiments (benchmark)");
            System.out.println(" 8) Change the coin system");
            System.out.println(" 9) Open the graphical interface (browser)");
            System.out.println(" 0) Exit");
            int choice = readInt("Choose: ", 0, 9);
            try {
                switch (choice) {
                    case 1: buySnack(); break;
                    case 2: compareForAmount(readInt("Amount in piasters: ", 0, 5_000_000)); break;
                    case 3: showTable(readInt("Amount in piasters (<= 2000 for a readable table): ", 0, 20000)); break;
                    case 4: counterExamples(); break;
                    case 5: System.out.print(new CounterExampleFinder(system).report()); break;
                    case 6: overlappingDemo(readInt("Amount in piasters (try 500..1000): ", 0, 5000)); break;
                    case 7: new Benchmark(askYesNo("Quick mode? (y/n): "), new File("results")).runAll(); break;
                    case 8: changeCoinSystem(); break;
                    case 9:
                        WebServer.launch(8080, true);
                        System.out.println("The menu still works here; the GUI keeps running until you exit.");
                        break;
                    default:
                        System.out.println("Goodbye!");
                        System.exit(0);
                        return;
                }
            } catch (IllegalArgumentException | IllegalStateException e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
    }

    private static void printBanner() {
        System.out.println("==============================================================");
        System.out.println("   SMART VENDING MACHINE - Alexandria University");
        System.out.println("   Change making: Greedy vs Dynamic Programming");
        System.out.println("   (all amounts in piasters, 100 piasters = 1 EGP)");
        System.out.println("==============================================================");
    }

    // --------------------------------------------------------------- part 1

    private static void buySnack() {
        System.out.println("Snacks:");
        for (int i = 0; i < SNACK_NAMES.length; i++) {
            System.out.printf("  %d) %-10s %s (%d piasters)%n", i + 1, SNACK_NAMES[i],
                    Money.format(SNACK_PRICES[i]), SNACK_PRICES[i]);
        }
        System.out.println("  " + (SNACK_NAMES.length + 1) + ") Other price");
        int s = readInt("Snack: ", 1, SNACK_NAMES.length + 1);
        int price = s <= SNACK_NAMES.length ? SNACK_PRICES[s - 1] : readInt("Price in piasters: ", 0, 5_000_000);
        int paid = readInt("Paid (piasters, e.g. 2000 = 20 EGP): ", 0, 5_000_000);
        sell(price, paid);
    }

    private static void sell(int price, int paid) {
        VendingMachine greedyMachine = new VendingMachine(new GreedyChangeMaker(system));
        VendingMachine dpMachine = new VendingMachine(new DPChangeMaker(system));
        System.out.println("Price " + Money.format(price) + ", paid " + Money.format(paid)
                + " -> change " + Money.format(paid - price));
        ChangeResult g = greedyMachine.sell(price, paid);
        ChangeResult d = dpMachine.sell(price, paid);
        System.out.println("  " + g);
        System.out.println("  " + d);
        verdict(g, d);
    }

    // --------------------------------------------------------------- part 2

    private static void compareForAmount(int amount) {
        ChangeMaker[] makers = {
                new GreedyChangeMaker(system),
                new DPChangeMaker(system),
                new MemoizedChangeMaker(system)
        };
        System.out.println("Change for " + amount + " piasters (" + Money.format(amount) + "):");
        ChangeResult greedyResult = null;
        ChangeResult dpResult = null;
        for (ChangeMaker m : makers) {
            ChangeResult r = m.makeChange(amount);
            System.out.println("  " + r + String.format("  [%.3f ms, theory %s]",
                    r.getElapsedNanos() / 1e6, m.getTimeComplexity()));
            if (m instanceof GreedyChangeMaker) {
                greedyResult = r;
            } else if (m instanceof DPChangeMaker) {
                dpResult = r;
            }
        }
        verdict(greedyResult, dpResult);
    }

    private static void verdict(ChangeResult greedy, ChangeResult dp) {
        if (!dp.isFound()) {
            System.out.println("  -> This amount cannot be returned with these coins at all.");
        } else if (!greedy.isFound()) {
            System.out.println("  -> GREEDY FAILED: it got stuck, but DP found change with "
                    + dp.totalCoins() + " coins!");
        } else if (greedy.totalCoins() > dp.totalCoins()) {
            System.out.println("  -> GREEDY IS NOT OPTIMAL here: " + greedy.totalCoins()
                    + " coins instead of " + dp.totalCoins() + ".");
        } else {
            System.out.println("  -> Both give the optimal number of coins (" + dp.totalCoins() + ").");
        }
    }

    // --------------------------------------------------------------- part 3

    private static void showTable(int amount) {
        DPChangeMaker dp = new DPChangeMaker(system);
        ChangeResult r = dp.makeChange(amount);
        System.out.println("Recurrence:  minCoins[0] = 0");
        System.out.println("             minCoins[x] = MIN over coins c <= x of { 1 + minCoins[x - c] }");
        System.out.println("lastCoin[x] stores the coin that gave the minimum (like the split table");
        System.out.println("in Matrix Chain Multiplication) and is used to rebuild the solution.");
        System.out.println();
        System.out.print(dp.tableToString(amount));
        System.out.println();
        if (!r.isFound()) {
            System.out.println("minCoins[" + amount + "] = INF -> no solution.");
            return;
        }
        System.out.println("Reconstruction (follow lastCoin back from x = " + amount + "):");
        int[] last = dp.getLastCoinTable();
        int x = amount;
        StringBuilder path = new StringBuilder();
        while (x > 0) {
            int c = system.getCoin(last[x]);
            System.out.printf("  x = %-6d take %-5d -> x = %d%n", x, c, x - c);
            path.append(path.length() == 0 ? "" : " + ").append(c);
            x -= c;
        }
        System.out.println("Coins: " + (path.length() == 0 ? "none" : path.toString()));
        System.out.println("Result: " + r);
    }

    // --------------------------------------------------------------- part 4

    private static void counterExamples() {
        System.out.println("Greedy makes the locally best choice (largest coin first). That is not");
        System.out.println("always globally best. Examples found automatically by comparing with DP:");
        for (int[] coins : COUNTER_SYSTEMS) {
            CoinSystem cs = new CoinSystem(coins);
            CounterExampleFinder f = new CounterExampleFinder(cs);
            CounterExampleFinder.Mismatch m = f.findSmallest(10000);
            System.out.println();
            System.out.println("Coins " + cs + ":");
            if (m == null) {
                System.out.println("  no counterexample up to 10000");
            } else {
                System.out.println("  smallest counterexample: " + m.getAmount() + " piasters");
                System.out.println("    " + m.getGreedy());
                System.out.println("    " + m.getOptimal());
                if (m.greedyFailedCompletely()) {
                    System.out.println("    -> greedy returned NOTHING although change exists!");
                } else {
                    System.out.println("    -> greedy uses " + (m.getGreedy().totalCoins() - m.getOptimal().totalCoins())
                            + " extra coin(s).");
                }
            }
        }
        System.out.println();
        System.out.println("Classic textbook example {1, 3, 4}, amount 6:");
        CoinSystem classic = new CoinSystem(1, 3, 4);
        System.out.println("  " + new GreedyChangeMaker(classic).makeChange(6));
        System.out.println("  " + new DPChangeMaker(classic).makeChange(6));
    }

    // --------------------------------------------------------------- part 6

    private static void overlappingDemo(int amount) {
        System.out.println("Number of steps to compute the minimum for " + amount + " piasters:");
        NaiveRecursiveChangeMaker naive = new NaiveRecursiveChangeMaker(system);
        ChangeResult n = naive.makeChange(amount);
        ChangeResult m = new MemoizedChangeMaker(system).makeChange(amount);
        ChangeResult t = new DPChangeMaker(system).makeChange(amount);
        if (naive.gaveUp()) {
            System.out.printf("  %-24s more than %,d calls - gave up (exponential!)%n",
                    "Naive recursion", NaiveRecursiveChangeMaker.MAX_CALLS);
        } else {
            System.out.printf("  %-24s %,12d recursive calls  %.3f ms%n", "Naive recursion",
                    n.getOperations(), n.getElapsedNanos() / 1e6);
        }
        System.out.printf("  %-24s %,12d coin checks      %.3f ms%n", "Memoized (top-down)",
                m.getOperations(), m.getElapsedNanos() / 1e6);
        System.out.printf("  %-24s %,12d coin checks      %.3f ms%n", "Tabulation (bottom-up)",
                t.getOperations(), t.getElapsedNanos() / 1e6);
        System.out.println("  Answer: " + t.breakdown());
        System.out.println("  (memoization only visits the amounts it really needs - multiples of "
                + system.gcd() + " -");
        System.out.println("   while tabulation fills every x from 1 to n; both are O(n*k) in the worst case.)");
        System.out.println("Like Fib(n) in the lecture: the naive version solves the same smaller");
        System.out.println("amounts again and again; storing them makes it O(n*k).");
    }

    // --------------------------------------------------------------- part 8

    private static void changeCoinSystem() {
        System.out.println("Enter coin values separated by spaces or commas,");
        System.out.println("or press Enter for the default " + new CoinSystem() + ":");
        System.out.print("> ");
        String line = in.nextLine().trim();
        if (line.isEmpty()) {
            system = new CoinSystem();
        } else {
            try {
                system = CoinSystem.parse(line);
            } catch (NumberFormatException e) {
                System.out.println("Invalid number. Coin system not changed.");
                return;
            }
        }
        System.out.println("Coin system is now " + system);
    }

    // ----------------------------------------------------------------- demo

    private static void runDemo() {
        printBanner();
        section("1) Selling snacks with the default coins " + system);
        sell(750, 2000);
        sell(1575, 5000);
        sell(2225, 10000);

        section("2) Greedy vs DP vs memoized DP for 3,775 piasters");
        compareForAmount(3775);

        section("3) DP tables + reconstruction for 175 piasters");
        showTable(175);

        section("4) Counterexamples: greedy is not always correct");
        counterExamples();

        section("5) Can the company trust greedy with the DEFAULT coins?");
        System.out.print(new CounterExampleFinder(new CoinSystem()).report());
        System.out.println();
        System.out.println("...and with coins {25, 100, 125}?");
        System.out.print(new CounterExampleFinder(new CoinSystem(25, 100, 125)).report());

        section("6) Overlapping sub-problems (why DP)");
        overlappingDemo(400);
        overlappingDemo(700);

        section("7) Benchmark: run  java -cp out vending.Main --benchmark");
    }

    private static void section(String title) {
        System.out.println();
        System.out.println("--------------------------------------------------------------");
        System.out.println(title);
        System.out.println("--------------------------------------------------------------");
    }

    // ---------------------------------------------------------------- input

    private static int readInt(String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            if (!in.hasNextLine()) {
                System.exit(0);
            }
            String line = in.nextLine().trim();
            try {
                int v = Integer.parseInt(line);
                if (v >= min && v <= max) {
                    return v;
                }
                System.out.println("Please enter a number between " + min + " and " + max + ".");
            } catch (NumberFormatException e) {
                System.out.println("Please enter a whole number.");
            }
        }
    }

    private static boolean askYesNo(String prompt) {
        System.out.print(prompt);
        if (!in.hasNextLine()) {
            return true;
        }
        return in.nextLine().trim().toLowerCase().startsWith("y");
    }
}
