package vending;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.BindException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * HTML/CSS graphical interface.
 *
 * Uses the HTTP server that is built into the JDK (com.sun.net.httpserver),
 * so no library is needed. The browser shows the pages in the web/ folder;
 * every calculation is still done by the Java classes of this project
 * (GreedyChangeMaker, DPChangeMaker, CounterExampleFinder, Benchmark, ...).
 *
 * Start:  java -cp out vending.Main --gui      then open http://localhost:8080
 *
 * API (all answers are JSON):
 *   /api/sell?coins=25,50,...&price=750&paid=2000[&stock=10,10,10,5,5,2]
 *   /api/trace?coins=...&amount=175
 *   /api/change?coins=...&amount=3775
 *   /api/table?coins=...&amount=175
 *   /api/check?coins=...
 *   /api/overlap?coins=...&amount=700
 *   /api/benchmark?quick=1
 */
public class WebServer {

    private static final int MAX_AMOUNT = 2_000_000;   // 20,000 EGP
    private static final int MAX_MEMO_AMOUNT = 300_000; // recursion depth limit
    private static final int MAX_TABLE_AMOUNT = 20_000;
    private static final int MAX_TABLE_ROWS = 2_000;
    private static final int MAX_OVERLAP_AMOUNT = 1_000;
    private static final int MAX_COIN = 1_000_000;
    private static final int MAX_COIN_TYPES = 20;
    private static final int MAX_TRACE_CELLS = 61;
    private static final int MAX_LIMITED_CHANGE = 200_000;   // 2,000 EGP

    private final File webDir;

    public WebServer(File webDir) {
        this.webDir = webDir;
    }

    /** Starts the server on the first free port from 'port' and opens the browser. */
    public static void launch(int port, boolean openBrowser) throws IOException {
        File web = findWebDir();
        WebServer app = new WebServer(web);
        HttpServer server = null;
        int used = port;
        for (int p = port; p < port + 10 && server == null; p++) {
            try {
                server = HttpServer.create(new InetSocketAddress("127.0.0.1", p), 0);
                used = p;
            } catch (BindException e) {
                // port busy, try the next one
            }
        }
        if (server == null) {
            throw new IOException("No free port between " + port + " and " + (port + 9));
        }
        app.register(server);
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();

        String url = "http://localhost:" + used + "/";
        System.out.println("==============================================================");
        System.out.println("  Smart Vending Machine GUI is running at  " + url);
        System.out.println("  (serving " + web.getAbsolutePath() + ")");
        System.out.println("  Close this window or press Ctrl+C to stop the server.");
        System.out.println("==============================================================");
        if (openBrowser) {
            try {
                if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                    Desktop.getDesktop().browse(new URI(url));
                }
            } catch (Exception e) {
                System.out.println("Open " + url + " in your browser.");
            }
        }
    }

    private static File findWebDir() throws IOException {
        String[] candidates = {"web", "../web", "../../web"};
        for (String c : candidates) {
            File f = new File(c);
            if (new File(f, "index.html").isFile()) {
                return f.getCanonicalFile();
            }
        }
        throw new IOException("Cannot find the web/ folder. Run the program from the project folder.");
    }

    // ------------------------------------------------------------- routing

    /** An API endpoint: takes the query parameters, returns an object to send as JSON. */
    private interface Endpoint {
        Object handle(Map<String, String> q) throws Exception;
    }

    private void register(HttpServer server) {
        api(server, "/api/sell", new Endpoint() {
            public Object handle(Map<String, String> q) { return sell(q); }
        });
        api(server, "/api/trace", new Endpoint() {
            public Object handle(Map<String, String> q) { return trace(q); }
        });
        api(server, "/api/change", new Endpoint() {
            public Object handle(Map<String, String> q) { return change(q); }
        });
        api(server, "/api/table", new Endpoint() {
            public Object handle(Map<String, String> q) { return table(q); }
        });
        api(server, "/api/check", new Endpoint() {
            public Object handle(Map<String, String> q) { return check(q); }
        });
        api(server, "/api/overlap", new Endpoint() {
            public Object handle(Map<String, String> q) { return overlap(q); }
        });
        api(server, "/api/benchmark", new Endpoint() {
            public Object handle(Map<String, String> q) { return benchmark(q); }
        });
        server.createContext("/", new HttpHandler() {
            public void handle(HttpExchange ex) throws IOException {
                serveStatic(ex);
            }
        });
    }

    private void api(HttpServer server, String path, final Endpoint endpoint) {
        server.createContext(path, new HttpHandler() {
            public void handle(HttpExchange ex) throws IOException {
                int status = 200;
                Object body;
                try {
                    body = endpoint.handle(parseQuery(ex.getRequestURI().getRawQuery()));
                } catch (IllegalArgumentException | IllegalStateException e) {
                    status = 400;
                    Map<String, Object> err = Json.obj();
                    err.put("error", e.getMessage());
                    body = err;
                } catch (Exception e) {
                    status = 500;
                    Map<String, Object> err = Json.obj();
                    err.put("error", "Server error: " + e);
                    body = err;
                }
                send(ex, status, "application/json; charset=utf-8",
                        Json.write(body).getBytes("UTF-8"));
            }
        });
    }

    private void serveStatic(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (path.equals("/")) {
            path = "/index.html";
        }
        File file = new File(webDir, path.substring(1)).getCanonicalFile();
        // only files inside web/ may be served (no "../" tricks)
        if (!file.getPath().startsWith(webDir.getPath() + File.separator) || !file.isFile()) {
            send(ex, 404, "text/plain; charset=utf-8", "Not found".getBytes("UTF-8"));
            return;
        }
        send(ex, 200, contentType(file.getName()), Files.readAllBytes(file.toPath()));
    }

    private static String contentType(String name) {
        if (name.endsWith(".html")) return "text/html; charset=utf-8";
        if (name.endsWith(".css")) return "text/css; charset=utf-8";
        if (name.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (name.endsWith(".svg")) return "image/svg+xml";
        if (name.endsWith(".png")) return "image/png";
        if (name.endsWith(".ico")) return "image/x-icon";
        return "application/octet-stream";
    }

    private static void send(HttpExchange ex, int status, String type, byte[] data) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, data.length);
        OutputStream os = ex.getResponseBody();
        os.write(data);
        os.close();
    }

    private static Map<String, String> parseQuery(String raw) throws IOException {
        Map<String, String> q = new HashMap<String, String>();
        if (raw == null || raw.isEmpty()) {
            return q;
        }
        for (String pair : raw.split("&")) {
            int eq = pair.indexOf('=');
            String key = eq < 0 ? pair : pair.substring(0, eq);
            String val = eq < 0 ? "" : pair.substring(eq + 1);
            q.put(URLDecoder.decode(key, "UTF-8"), URLDecoder.decode(val, "UTF-8"));
        }
        return q;
    }

    // ------------------------------------------------------------ helpers

    private static CoinSystem coins(Map<String, String> q) {
        String text = q.get("coins");
        if (text == null || text.trim().isEmpty()) {
            return new CoinSystem();
        }
        CoinSystem cs;
        try {
            cs = CoinSystem.parse(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Coins must be whole numbers, e.g. 25,50,100.");
        }
        if (cs.size() > MAX_COIN_TYPES) {
            throw new IllegalArgumentException("At most " + MAX_COIN_TYPES + " coin types.");
        }
        if (cs.largest() > MAX_COIN) {
            throw new IllegalArgumentException("Coins must be at most " + MAX_COIN + " piasters.");
        }
        return cs;
    }

    /** Optional "stock" parameter: one count per coin, in ascending coin order. */
    private static CoinStock stockParam(Map<String, String> q, CoinSystem cs) {
        String text = q.get("stock");
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        String[] parts = text.trim().split("[,\\s]+");
        if (parts.length != cs.size()) {
            throw new IllegalArgumentException("Give one stock count per coin (" + cs.size() + " coins).");
        }
        int[] counts = new int[parts.length];
        try {
            for (int i = 0; i < parts.length; i++) {
                counts[i] = Integer.parseInt(parts[i]);
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Stock counts must be whole numbers.");
        }
        return new CoinStock(cs, counts);
    }

    private static int intParam(Map<String, String> q, String name, int min, int max) {
        String v = q.get(name);
        if (v == null || v.trim().isEmpty()) {
            throw new IllegalArgumentException("Missing value: " + name);
        }
        int x;
        try {
            x = Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(name + " must be a whole number of piasters.");
        }
        if (x < min || x > max) {
            throw new IllegalArgumentException(name + " must be between " + min + " and " + max + ".");
        }
        return x;
    }

    private static Map<String, Object> result(ChangeResult r, CoinSystem cs, String complexity) {
        Map<String, Object> m = Json.obj();
        m.put("algorithm", r.getAlgorithmName());
        m.put("complexity", complexity);
        m.put("amount", r.getAmount());
        m.put("found", r.isFound());
        m.put("totalCoins", r.isFound() ? r.totalCoins() : null);
        m.put("breakdown", r.breakdown());
        m.put("ops", r.getOperations());
        m.put("ms", r.getElapsedNanos() / 1e6);
        List<Object> list = Json.list();
        for (int i = cs.size() - 1; i >= 0; i--) {
            if (r.getCount(i) > 0) {
                Map<String, Object> c = Json.obj();
                c.put("value", cs.getCoin(i));
                c.put("count", r.getCount(i));
                list.add(c);
            }
        }
        m.put("coins", list);
        return m;
    }

    private static Map<String, Object> verdict(ChangeResult greedy, ChangeResult dp) {
        Map<String, Object> v = Json.obj();
        if (!dp.isFound()) {
            v.put("type", "impossible");
            v.put("text", "This amount cannot be returned with these coins at all.");
        } else if (!greedy.isFound()) {
            v.put("type", "greedy-failed");
            v.put("text", "Greedy got stuck and returned nothing, but DP found change with "
                    + dp.totalCoins() + " coins.");
        } else if (greedy.totalCoins() > dp.totalCoins()) {
            v.put("type", "greedy-worse");
            v.put("text", "Greedy is NOT optimal here: " + greedy.totalCoins()
                    + " coins instead of " + dp.totalCoins() + ".");
        } else {
            v.put("type", "same");
            v.put("text", "Both algorithms give the optimal answer: " + dp.totalCoins() + " coins.");
        }
        return v;
    }

    // ---------------------------------------------------------- endpoints

    private Object sell(Map<String, String> q) {
        CoinSystem cs = coins(q);
        int price = intParam(q, "price", 0, MAX_AMOUNT);
        int paid = intParam(q, "paid", 0, MAX_AMOUNT);
        CoinStock stock = stockParam(q, cs);
        Map<String, Object> m = Json.obj();
        m.put("price", price);
        m.put("paid", paid);
        m.put("change", paid - price);

        if (stock == null) {                      // unlimited coins
            ChangeResult g = new VendingMachine(new GreedyChangeMaker(cs)).sell(price, paid);
            ChangeResult d = new VendingMachine(new DPChangeMaker(cs)).sell(price, paid);
            m.put("limited", false);
            m.put("greedy", result(g, cs, "O(k)"));
            m.put("dp", result(d, cs, "O(n·k)"));
            m.put("verdict", verdict(g, d));
            return m;
        }

        if (paid - price > MAX_LIMITED_CHANGE) {
            throw new IllegalArgumentException("With limited stock the change must be at most "
                    + Money.format(MAX_LIMITED_CHANGE) + ".");
        }
        // limited stock: greedy is computed first (comparison only), then the
        // machine sells with the limited-stock DP and takes the coins out of the stock
        ChangeResult g = new LimitedStockGreedyChangeMaker(stock).makeChange(Math.max(0, paid - price));
        VendingMachine machine = new VendingMachine(stock);
        ChangeResult d = machine.sell(price, paid);
        m.put("limited", true);
        m.put("greedy", result(g, cs, "O(k)"));
        m.put("dp", result(d, cs, "O(n·k·s)"));
        m.put("exactChangeOnly", !d.isFound());
        m.put("message", VendingMachine.message(d));
        m.put("stockAfter", stock.getAvailable());
        if (!d.isFound()) {
            Map<String, Object> v = Json.obj();
            v.put("type", "exact-change");
            v.put("text", VendingMachine.EXACT_CHANGE_ONLY + ": the coins in the machine cannot make "
                    + Money.format(paid - price) + ". The sale is cancelled and your money is returned.");
            m.put("verdict", v);
        } else {
            m.put("verdict", verdict(g, d));
        }
        return m;
    }

    /** Every step of the bottom-up DP, for the step-by-step animation. */
    private Object trace(Map<String, String> q) {
        CoinSystem cs = coins(q);
        final int g = cs.gcd();
        int amount = intParam(q, "amount", 0, (MAX_TRACE_CELLS - 1) * g);
        final List<Object> steps = Json.list();
        DPChangeMaker dp = new DPChangeMaker(cs);
        dp.setStepListener(new DPChangeMaker.StepListener() {
            public void onCheck(int x, int coinIndex, int coin, int candidate, int before, boolean improved) {
                if (x % g != 0) {
                    return;                       // never reachable, stays INF: not animated
                }
                Map<String, Object> st = Json.obj();
                st.put("type", "check");
                st.put("x", x);
                st.put("coin", coin);
                st.put("from", coin <= x ? x - coin : null);
                st.put("tooBig", coin > x);
                st.put("candidate", candidate == DPChangeMaker.INF ? null : candidate);
                st.put("before", before == DPChangeMaker.INF ? null : before);
                st.put("improved", improved);
                steps.add(st);
            }

            public void onCellDone(int x, int minCoins, int lastCoinIndex) {
                if (x % g != 0) {
                    return;
                }
                Map<String, Object> st = Json.obj();
                st.put("type", "done");
                st.put("x", x);
                st.put("value", minCoins == DPChangeMaker.INF ? null : minCoins);
                st.put("last", lastCoinIndex < 0 ? null : cs.getCoin(lastCoinIndex));
                steps.add(st);
            }
        });
        ChangeResult r = dp.makeChange(amount);

        List<Object> cells = Json.list();
        for (int x = 0; x <= amount; x += g) {
            cells.add(x);
        }
        Map<String, Object> m = Json.obj();
        m.put("amount", amount);
        m.put("gcd", g);
        m.put("coins", cs.getCoins());
        m.put("cells", cells);
        m.put("steps", steps);
        m.put("totalChecks", r.getOperations());
        m.put("result", result(r, cs, "O(n·k)"));
        return m;
    }

    private Object change(Map<String, String> q) {
        CoinSystem cs = coins(q);
        int amount = intParam(q, "amount", 0, MAX_AMOUNT);
        ChangeResult g = new GreedyChangeMaker(cs).makeChange(amount);
        ChangeResult d = new DPChangeMaker(cs).makeChange(amount);
        Map<String, Object> m = Json.obj();
        m.put("amount", amount);
        m.put("coins", cs.getCoins());
        m.put("greedy", result(g, cs, "O(k)"));
        m.put("dp", result(d, cs, "O(n·k)"));
        if (amount / cs.smallest() <= MAX_MEMO_AMOUNT) {
            m.put("memo", result(new MemoizedChangeMaker(cs).makeChange(amount), cs, "O(n·k)"));
        } else {
            m.put("memo", null);
        }
        m.put("verdict", verdict(g, d));
        return m;
    }

    private Object table(Map<String, String> q) {
        CoinSystem cs = coins(q);
        int amount = intParam(q, "amount", 0, MAX_TABLE_AMOUNT);
        DPChangeMaker dp = new DPChangeMaker(cs);
        ChangeResult r = dp.makeChange(amount);
        int[] min = dp.getMinCoinsTable();
        int[] last = dp.getLastCoinTable();
        int g = cs.gcd();

        // the cells on the reconstruction path are highlighted in the GUI
        boolean[] onPath = new boolean[amount + 1];
        List<Object> path = Json.list();
        if (r.isFound()) {
            int x = amount;
            onPath[0] = true;
            while (x > 0) {
                onPath[x] = true;
                int c = cs.getCoin(last[x]);
                Map<String, Object> step = Json.obj();
                step.put("x", x);
                step.put("coin", c);
                step.put("next", x - c);
                path.add(step);
                x -= c;
            }
        }

        List<Object> rows = Json.list();
        int shown = 0;
        boolean truncated = false;
        for (int x = 0; x <= amount; x += g) {
            if (shown >= MAX_TABLE_ROWS && !onPath[x] && x != amount) {
                truncated = true;
                continue;
            }
            Map<String, Object> row = Json.obj();
            row.put("x", x);
            row.put("min", min[x] == DPChangeMaker.INF ? null : min[x]);
            row.put("last", last[x] < 0 ? null : cs.getCoin(last[x]));
            row.put("from", last[x] < 0 ? null : x - cs.getCoin(last[x]));
            row.put("onPath", onPath[x]);
            rows.add(row);
            shown++;
        }

        Map<String, Object> m = Json.obj();
        m.put("amount", amount);
        m.put("gcd", g);
        m.put("hiddenRows", amount - amount / g);
        m.put("truncated", truncated);
        m.put("rows", rows);
        m.put("path", path);
        m.put("result", result(r, cs, "O(n·k)"));
        return m;
    }

    private Object check(Map<String, String> q) {
        CoinSystem cs = coins(q);
        CounterExampleFinder f = new CounterExampleFinder(cs);
        Map<String, Object> m = Json.obj();
        m.put("coins", cs.getCoins());
        m.put("gcd", cs.gcd());
        boolean theorem = f.theoremApplies();
        m.put("theoremApplies", theorem);
        int limit = theorem ? f.proofBound() : Math.min(Math.max(10 * cs.largest(), 10000), MAX_AMOUNT);
        m.put("bound", theorem ? f.proofBound() : null);
        m.put("checkedUpTo", limit);
        long start = System.nanoTime();
        CounterExampleFinder.Mismatch mm = f.findSmallest(limit);
        m.put("ms", (System.nanoTime() - start) / 1e6);
        if (mm == null) {
            m.put("counterexample", null);
            m.put("canonical", theorem);   // proved only when the theorem applies
        } else {
            Map<String, Object> c = Json.obj();
            c.put("amount", mm.getAmount());
            c.put("greedy", result(mm.getGreedy(), cs, "O(k)"));
            c.put("dp", result(mm.getOptimal(), cs, "O(n·k)"));
            c.put("greedyFailed", mm.greedyFailedCompletely());
            m.put("counterexample", c);
            m.put("canonical", false);
        }
        return m;
    }

    private Object overlap(Map<String, String> q) {
        CoinSystem cs = coins(q);
        int amount = intParam(q, "amount", 0, MAX_OVERLAP_AMOUNT);
        NaiveRecursiveChangeMaker naive = new NaiveRecursiveChangeMaker(cs);
        ChangeResult n = naive.makeChange(amount);
        ChangeResult memo = new MemoizedChangeMaker(cs).makeChange(amount);
        ChangeResult tab = new DPChangeMaker(cs).makeChange(amount);

        Map<String, Object> m = Json.obj();
        m.put("amount", amount);
        Map<String, Object> nm = Json.obj();
        nm.put("ops", n.getOperations());
        nm.put("ms", n.getElapsedNanos() / 1e6);
        nm.put("gaveUp", naive.gaveUp());
        nm.put("limit", NaiveRecursiveChangeMaker.MAX_CALLS);
        m.put("naive", nm);
        Map<String, Object> mm = Json.obj();
        mm.put("ops", memo.getOperations());
        mm.put("ms", memo.getElapsedNanos() / 1e6);
        m.put("memo", mm);
        Map<String, Object> tm = Json.obj();
        tm.put("ops", tab.getOperations());
        tm.put("ms", tab.getElapsedNanos() / 1e6);
        m.put("tab", tm);
        m.put("answer", result(tab, cs, "O(n·k)"));
        return m;
    }

    /** Only one benchmark at a time, otherwise the timings disturb each other. */
    private synchronized Object benchmark(Map<String, String> q) {
        boolean quick = !"0".equals(q.get("quick"));
        Benchmark b = new Benchmark(quick, null);
        b.warmUp();

        CoinSystem cs = new CoinSystem();
        GreedyChangeMaker greedy = new GreedyChangeMaker(cs);
        DPChangeMaker dp = new DPChangeMaker(cs);
        int points = b.getDoublings();
        List<Object> amounts = Json.list();
        double[] logN = new double[points];
        double[] logG = new double[points];
        double[] logD = new double[points];
        for (int i = 0; i < points; i++) {
            int n = 1000 << i;
            double gNs = b.timeGreedy(greedy, n);
            long dNs = b.timeDP(dp, n);
            Map<String, Object> p = Json.obj();
            p.put("n", n);
            p.put("greedyNs", gNs);
            p.put("greedyOps", greedy.makeChange(n).getOperations());
            p.put("dpMs", dNs / 1e6);
            p.put("dpOps", dp.makeChange(n).getOperations());
            amounts.add(p);
            logN[i] = Math.log(n);
            logG[i] = Math.log(gNs);
            logD[i] = Math.log(dNs);
        }

        int n = 512000;
        int[] pool = Benchmark.coinPool();
        List<Object> coinRows = Json.list();
        double[] ks = new double[pool.length];
        double[] ms = new double[pool.length];
        for (int k = 1; k <= pool.length; k++) {
            CoinSystem s = new CoinSystem(Arrays.copyOf(pool, k));
            DPChangeMaker d = new DPChangeMaker(s);
            long dNs = b.timeDP(d, n);
            Map<String, Object> p = Json.obj();
            p.put("k", k);
            p.put("coins", s.getCoins());
            p.put("dpMs", dNs / 1e6);
            p.put("dpOps", d.makeChange(n).getOperations());
            coinRows.add(p);
            ks[k - 1] = k;
            ms[k - 1] = dNs / 1e6;
        }
        double slopeK = Benchmark.slope(ks, ms);
        double interceptK = Benchmark.mean(ms) - slopeK * Benchmark.mean(ks);

        Map<String, Object> m = Json.obj();
        m.put("defaultCoins", cs.getCoins());
        m.put("amounts", amounts);
        m.put("greedySlope", Benchmark.slope(logN, logG));
        m.put("dpSlope", Benchmark.slope(logN, logD));
        m.put("coinsN", n);
        m.put("coinRows", coinRows);
        m.put("fitA", interceptK);
        m.put("fitB", slopeK);
        m.put("fitR2", Benchmark.rSquared(ks, ms, interceptK, slopeK));
        m.put("sink", b.getSink() % 2);  // keeps the JIT from skipping the timed work
        return m;
    }
}
