package vending;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Arrays;

/**
 * Experimental running-time measurement (compare with the theory):
 *
 *   Experiment 1 - vary the amount n, keep the default k = 6 coins.
 *       Theory: Greedy O(k) -> time stays flat.
 *               DP O(n*k)   -> doubling n doubles the time.
 *
 *   Experiment 2 - fix n, vary the number of coin types k.
 *       Theory: DP time grows linearly with k.
 *
 * Measurement method (Lecture 3 warns that raw time depends on the machine,
 * so we also count the dominant statement, which does NOT):
 *   - JIT warm-up runs first (results discarded),
 *   - each point is the MEDIAN of several runs (robust to GC pauses),
 *   - greedy is so fast that one call is below the timer resolution, so we
 *     time a batch of calls and divide.
 * The slope of log(time) vs log(n) estimates the exponent: ~0 means O(1) in n,
 * ~1 means linear in n.
 */
public class Benchmark {

    private static final int[] COIN_POOL =
            {25, 50, 100, 200, 500, 1000, 2000, 5000, 10000, 20000, 50000, 100000};

    private final int runs;
    private final int doublings;
    private final File outputDir;
    private long sink; // prevents the JIT from removing "unused" work

    public Benchmark(boolean quick, File outputDir) {
        this.runs = quick ? 5 : 11;
        this.doublings = quick ? 8 : 11;
        this.outputDir = outputDir;
    }

    public void runAll() throws IOException {
        if (outputDir != null && !outputDir.exists() && !outputDir.mkdirs()) {
            throw new IOException("Cannot create " + outputDir);
        }
        System.out.println("Warming up the JIT compiler...");
        warmUp();
        experimentVaryAmount();
        experimentVaryCoins();
    }

    void warmUp() {
        CoinSystem cs = new CoinSystem();
        GreedyChangeMaker g = new GreedyChangeMaker(cs);
        DPChangeMaker d = new DPChangeMaker(cs);
        for (int i = 0; i < 20000; i++) {
            sink += g.makeChange(1000 + 25 * (i % 400)).totalCoins();
        }
        for (int i = 0; i < 30; i++) {
            sink += d.makeChange(50000).totalCoins();
        }
    }

    /** Median time (ns) of one DP call. */
    long timeDP(DPChangeMaker dp, int amount) {
        System.gc();                       // start each point with a clean heap
        sink += dp.makeChange(amount).totalCoins();   // one untimed run for this size
        long[] t = new long[runs];
        for (int r = 0; r < runs; r++) {
            long start = System.nanoTime();
            sink += dp.makeChange(amount).totalCoins();
            t[r] = System.nanoTime() - start;
        }
        return median(t);
    }

    /** Median time (ns) of one greedy call, measured over batches. */
    double timeGreedy(GreedyChangeMaker g, int amount) {
        final int batch = 100000;
        double[] t = new double[runs];
        for (int r = 0; r < runs; r++) {
            long start = System.nanoTime();
            for (int i = 0; i < batch; i++) {
                sink += g.makeChange(amount).totalCoins();
            }
            t[r] = (System.nanoTime() - start) / (double) batch;
        }
        Arrays.sort(t);
        return t[t.length / 2];
    }

    private static long median(long[] a) {
        long[] c = a.clone();
        Arrays.sort(c);
        return c[c.length / 2];
    }

    private void experimentVaryAmount() throws IOException {
        CoinSystem cs = new CoinSystem();
        int k = cs.size();
        GreedyChangeMaker greedy = new GreedyChangeMaker(cs);
        DPChangeMaker dp = new DPChangeMaker(cs);

        System.out.println();
        System.out.println("=== Experiment 1: vary amount n (coins " + cs + ", k = " + k + ") ===");
        System.out.printf("%10s | %12s | %10s | %12s | %14s | %10s | %12s%n",
                "n", "greedy ns", "greedy ops", "DP ms", "DP ops (n*k)", "DP ratio", "ns per op");
        System.out.println("-----------+--------------+------------+--------------+----------------+------------+-------------");

        int points = doublings;
        double[] logN = new double[points];
        double[] logGreedy = new double[points];
        double[] logDP = new double[points];
        PrintWriter csv = openCsv("benchmark_amount.csv",
                "n_piasters,k,greedy_ns,greedy_ops,dp_ns,dp_ops,dp_ns_per_op");

        long prevDP = -1;
        for (int i = 0; i < points; i++) {
            int n = 1000 << i;                             // 1000, 2000, 4000, ...
            double gNs = timeGreedy(greedy, n);
            long gOps = greedy.makeChange(n).getOperations();
            long dNs = timeDP(dp, n);
            long dOps = dp.makeChange(n).getOperations();
            String ratio = prevDP < 0 ? "-" : String.format("%.2f", dNs / (double) prevDP);
            double nsPerOp = dNs / (double) dOps;
            System.out.printf("%10d | %12.1f | %10d | %12.3f | %14d | %10s | %12.3f%n",
                    n, gNs, gOps, dNs / 1e6, dOps, ratio, nsPerOp);
            if (csv != null) {
                csv.printf("%d,%d,%.2f,%d,%d,%d,%.4f%n", n, k, gNs, gOps, dNs, dOps, nsPerOp);
            }
            logN[i] = Math.log(n);
            logGreedy[i] = Math.log(gNs);
            logDP[i] = Math.log(dNs);
            prevDP = dNs;
        }
        closeCsv(csv);

        System.out.println();
        System.out.printf("Growth exponent (slope of log time vs log n):%n");
        System.out.printf("   Greedy: %.2f   (theory: 0, time does not depend on n)%n", slope(logN, logGreedy));
        System.out.printf("   DP    : %.2f   (theory: 1, linear in n for fixed k)%n", slope(logN, logDP));
        System.out.println("   DP ratio column ~ 2.0 means: doubling n doubles the time, as O(n*k) predicts.");
    }

    private void experimentVaryCoins() throws IOException {
        int n = 512000;
        System.out.println();
        System.out.println("=== Experiment 2: vary number of coin types k (n = " + n + ") ===");
        System.out.printf("%4s | %-70s | %12s | %14s | %12s%n", "k", "coins", "DP ms", "DP ops", "greedy ns");
        System.out.println("-----+------------------------------------------------------------------------+--------------+----------------+-------------");
        PrintWriter csv = openCsv("benchmark_coins.csv", "k,n_piasters,dp_ns,dp_ops,greedy_ns");

        int points = COIN_POOL.length;
        double[] ks = new double[points];
        double[] ms = new double[points];
        for (int k = 1; k <= points; k++) {
            CoinSystem cs = new CoinSystem(Arrays.copyOf(COIN_POOL, k));
            DPChangeMaker dp = new DPChangeMaker(cs);
            GreedyChangeMaker greedy = new GreedyChangeMaker(cs);
            long dNs = timeDP(dp, n);
            long dOps = dp.makeChange(n).getOperations();
            double gNs = timeGreedy(greedy, n);
            System.out.printf("%4d | %-70s | %12.3f | %14d | %12.3f%n",
                    k, cs, dNs / 1e6, dOps, gNs);
            if (csv != null) {
                csv.printf("%d,%d,%d,%d,%.2f%n", k, n, dNs, dOps, gNs);
            }
            ks[k - 1] = k;
            ms[k - 1] = dNs / 1e6;
        }
        closeCsv(csv);
        double b = slope(ks, ms);
        double a = mean(ms) - b * mean(ks);
        System.out.printf("%nLinear fit:  DP time = %.3f ms + %.3f ms * k     (R^2 = %.3f)%n",
                a, b, rSquared(ks, ms, a, b));
        System.out.println("R^2 close to 1 means the time grows in a straight line with k, as O(n*k) predicts.");
        System.out.println("The constant part a is the per-amount work that does not depend on k");
        System.out.println("(allocating the two tables and setting minCoins[x] = INF for every x).");
    }

    /** Least-squares slope of y against x. */
    static double slope(double[] x, double[] y) {
        int n = x.length;
        double mx = 0, my = 0;
        for (int i = 0; i < n; i++) {
            mx += x[i];
            my += y[i];
        }
        mx /= n;
        my /= n;
        double num = 0, den = 0;
        for (int i = 0; i < n; i++) {
            num += (x[i] - mx) * (y[i] - my);
            den += (x[i] - mx) * (x[i] - mx);
        }
        return num / den;
    }

    static double mean(double[] v) {
        double s = 0;
        for (double d : v) {
            s += d;
        }
        return s / v.length;
    }

    /** Coefficient of determination of the line y = a + b x. */
    static double rSquared(double[] x, double[] y, double a, double b) {
        double my = mean(y), ssRes = 0, ssTot = 0;
        for (int i = 0; i < x.length; i++) {
            double e = y[i] - (a + b * x[i]);
            ssRes += e * e;
            ssTot += (y[i] - my) * (y[i] - my);
        }
        return 1 - ssRes / ssTot;
    }

    private PrintWriter openCsv(String name, String header) throws IOException {
        if (outputDir == null) {
            return null;
        }
        PrintWriter pw = new PrintWriter(new FileWriter(new File(outputDir, name)));
        pw.println(header);
        return pw;
    }

    private void closeCsv(PrintWriter pw) {
        if (pw != null) {
            pw.close();
            System.out.println("(saved to " + outputDir.getPath() + ")");
        }
    }

    /** Number of amounts tried in experiment 1 (1000, 2000, 4000, ...). */
    int getDoublings() {
        return doublings;
    }

    static int[] coinPool() {
        return COIN_POOL.clone();
    }

    public long getSink() {
        return sink;
    }
}
