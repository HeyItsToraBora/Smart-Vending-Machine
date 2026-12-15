# The Smart Vending Machine: Greedy vs. Dynamic Programming

Basics of Algorithms final project, written in Java. It uses only the standard library and runs on Java 8 or newer.

A vending machine must return change using **as few coins as possible**.
All amounts are in **piasters** (100 piasters = 1 EGP). The default coin system is
`{25, 50, 100, 500, 1000, 2000}`.

This project:

1. implements a **greedy** algorithm and a **dynamic programming** algorithm for the same problem,
2. shows with **counterexamples** that greedy is fast but not always correct,
3. **reconstructs the optimal coins** (not only their number) from the DP table,
4. **measures the running time** and compares it with the theoretical complexity,
5. **proves** that the company *can* trust greedy for the default coins, but not for other coin systems.

---

## 1. How to run

### Graphical interface (HTML + CSS)
Double-click **`gui.bat`** (or run `java -cp out vending.Main --gui`). It compiles the project, starts a small
web server inside Java, and opens **http://localhost:8080** in your browser. Keep the black window open while you
use the GUI. If port 8080 is busy, the next free port is used and printed in that window.

| Tab | What it shows |
|---|---|
| Vending machine | Pick a snack, insert coins and notes, press *Buy*. Greedy's and DP's change drop into two trays side by side. |
| Compare algorithms | Greedy, DP tabulation and DP memoization on any amount: coins, number of steps, time and complexity. |
| DP table | The `minCoins` / `lastCoin` tables with the reconstruction path highlighted. |
| Is greedy safe? | The canonical proof for the current coins, plus counterexample cards ({25,100,125}, {200,500}, ...). |
| Why DP? | Naive recursion vs memoization vs tabulation, as an operation count (the Fibonacci idea from the lecture). |
| Running time | Runs the benchmark in Java and draws the log-log chart, the k chart and the measurements table. |

You can edit the coin system in the top bar. Every tab then uses the new coins.
The browser only **displays** results. Every number comes from the Java classes through `WebServer.java`,
which uses the HTTP server built into the JDK, so nothing has to be installed.

### Windows (double-click or from `cmd`)
```
gui.bat              graphical interface in the browser
run.bat              interactive menu
run.bat --demo       prints every part of the project
run.bat --benchmark  timing experiments (CSV saved in results\)
test.bat             runs the tests
```

### Any OS (terminal)
```
javac -d out src/vending/*.java test/vending/*.java
java -cp out vending.Main              # menu
java -cp out vending.Main --gui        # HTML/CSS interface at http://localhost:8080
java -cp out vending.Main --demo
java -cp out vending.Main --benchmark  # add --quick for a shorter run
java -cp out vending.TestRunner        # 23 tests
```

### IntelliJ / NetBeans / Eclipse
Create a Java project, mark `src` (and `test`) as source folders, and run `vending.Main`.

### Menu
```
 1) Buy a snack (price + payment -> change)
 2) Make change for an amount (compare all algorithms)
 3) Show the DP tables and the reconstruction
 4) Counterexamples: when greedy is WRONG
 5) Can the company trust greedy for the current coins? (proof)
 6) Overlapping sub-problems: naive vs memoized vs tabulation
 7) Run timing experiments (benchmark)
 8) Change the coin system
 9) Open the graphical interface (browser)
```

---

## 2. Project structure (OOP design)

```
src/vending/
  CoinSystem.java                 coin denominations (sorted, validated, encapsulated)
  ChangeResult.java               the answer: coins of each type, total, operation count, time
  ChangeMaker.java                ABSTRACT base class for all algorithms
    GreedyChangeMaker.java          greedy, O(k)
    DPChangeMaker.java              DP bottom-up tabulation + reconstruction, O(n*k)
    MemoizedChangeMaker.java        DP top-down memoization, O(n*k)
    NaiveRecursiveChangeMaker.java  plain recursion (exponential), for comparison only
  CounterExampleFinder.java       greedy vs DP on many amounts + canonical proof
  VendingMachine.java             sells a snack using any ChangeMaker
  Benchmark.java                  timing experiments, CSV output
  Money.java                      piasters -> "12.50 EGP"
  Main.java                       menu / demo / benchmark / GUI entry point
  WebServer.java                  built-in HTTP server: serves web/ and a JSON API for the GUI
  Json.java                       tiny JSON writer (no library)
web/
  index.html                      GUI page structure
  style.css                       GUI styles (machine, coins and notes, tables, charts)
  app.js                          sends inputs to the Java server and draws the results
test/vending/TestRunner.java      23 tests (no external libraries)
results/                          benchmark CSVs and charts
```

OOP concepts from the revision sessions:
* **Encapsulation**: private fields and getters. `CoinSystem.getCoins()` returns a copy.
* **Inheritance and abstraction**: every algorithm `extends ChangeMaker` and implements `solve()`.
* **Polymorphism**: `VendingMachine` holds a `ChangeMaker`, so the same machine works with greedy or DP.
* **Constructor overloading**: `new CoinSystem()` gives the default coins. `new CoinSystem(25, 100, 125)` gives custom coins.
* **Static members**: `VendingMachine.getMachinesInstalled()`, `CoinSystem.DEFAULT_COINS`.

**Notation used below:** n is the amount in piasters, and k is the number of coin types (k = 6 by default).

---

## 3. Greedy algorithm (Lecture 10)

This follows the lecture's `Greedy(P)` template:

| Step | In this problem |
|---|---|
| Candidate set | the coin types, largest first |
| Feasibility | a coin is feasible if `coin <= remaining` |
| Selection (locally optimal) | take the largest feasible coin as many times as it fits |

```
Greedy(amount)
    remaining = amount
    for i = k-1 down to 0
        if coin[i] <= remaining
            count[i]  = remaining / coin[i]
            remaining = remaining - count[i] * coin[i]
    if remaining == 0 return count  else "no solution"
```

**Time O(k)**: the loop runs k times, and the division replaces taking coins one at a time.
**Space O(k)**.

---

## 4. Dynamic programming (Lecture Week 12)

The lecture's four DP steps:

**1. Optimal substructure.** Suppose an optimal answer for amount x contains coin c. Then the other coins must
form an optimal answer for x − c. If they didn't, we could swap them for fewer coins and get a better answer for x.

**2. Recursive definition.**
```
                0                                          x = 0
minCoins[x] =
                MIN { 1 + minCoins[x - c_i]  :  c_i <= x }  x > 0     (INF if impossible)
```
The sub-problems **overlap**. For example, `minCoins[100]` is needed by 125, 150, 200, 600, and many other amounts,
just like `Fib(2)` in the lecture.

**3. Bottom-up computation (tabulation).** Fill the table for x = 1, 2, …, n.

**4. Construct the solution.** A second table `lastCoin[x]` stores which coin gave the minimum. It plays the same role
as the *split table* in Matrix Chain Multiplication. Walk back from n:

```
x = n
while x > 0
    count[lastCoin[x]]++
    x = x - coin[lastCoin[x]]
```

Example for 175 piasters (menu option 3):

```
       x |   minCoins |   lastCoin
       0 |          0 |          -
      25 |          1 |         25
      50 |          1 |         50
      75 |          2 |         25
     100 |          1 |        100
     125 |          2 |         25
     150 |          2 |         50
     175 |          3 |         25
Reconstruction: 175 -(25)-> 150 -(50)-> 100 -(100)-> 0   =>  25 + 50 + 100 (3 coins)
```

**Time O(n·k)**: the inner check runs exactly n·k times, and the program counts it (`ops = n*k` in every run).
Reconstruction adds O(n / smallest coin) steps. **Space O(n)** for the two tables.
DP is *pseudo-polynomial*: n is the **value** of the amount, not the size of the input.

### Three ways to solve the same recurrence (like Fib in the lecture)

| Method | Steps for 700 piasters | Complexity |
|---|---|---|
| Naive recursion | 9,776,704 calls | exponential |
| Memoized (top-down) | 168 coin checks | O(n·k) |
| Tabulation (bottom-up) | 4,200 coin checks | O(n·k) |

Memoization does fewer checks here because it only visits amounts it actually needs, which are multiples of 25.
Tabulation fills every x. Both are O(n·k) in the worst case.

---

## 5. Greedy is not always correct: counterexamples

These were found automatically by `CounterExampleFinder`, which compares greedy with DP on every amount:

| Coin system | Amount | Greedy | Optimal (DP) |
|---|---|---|---|
| `{25, 100, 125}` (a new 1.25 EGP coin) | 200 | 125 + 25 + 25 + 25 = **4 coins** | 100 + 100 = **2 coins** |
| `{25, 100, 150, 500}` (a new 1.50 EGP coin) | 200 | 150 + 25 + 25 = **3 coins** | 100 + 100 = **2 coins** |
| `{200, 500}` (out of small coins) | 600 | 500, then stuck: **NO CHANGE** | 200 + 200 + 200 = **3 coins** |
| `{1, 3, 4}` (textbook) | 6 | 4 + 1 + 1 = 3 coins | 3 + 3 = 2 coins |

Greedy's locally best choice (the biggest coin) can lead to a worse total. In the `{200, 500}` case it can even
**fail to give any change** when a valid answer exists.

---

## 6. Can the company trust greedy for the default coins? Yes, and here is the proof

Testing a few amounts is not a proof. A coin system where greedy is always optimal is called **canonical**.
The theorem of **Kozen & Zaks (1994)** says that for coins 1 = c₁ < … < c_k, if greedy is *not* optimal,
then the **smallest** counterexample is below c₍k−1₎ + c_k.

* The default coins all divide by g = gcd = 25. Dividing by 25 gives `{1, 2, 4, 20, 40, 80}`, which contains 1,
  so the theorem applies. Amounts that are not multiples of 25 cannot be paid by any algorithm.
* The bound is 1000 + 2000 = **3000** piasters.
* The program checks **every amount from 1 to 3000** against DP and finds no difference.

**Therefore the default coin system is canonical: greedy is optimal for every amount.**
The tests also check all amounts up to 100,000.

With `{25, 100, 125}` the same check finds a counterexample at 200, so greedy is not safe there.

---

## 7. Experimental running time vs. theory

Measurement method: JIT warm-up, then the **median** of 11 runs for each point. Greedy is too fast to time one call,
so each greedy measurement times a batch of 100,000 calls and divides. Lecture 3 points out that raw time depends on
the machine, so the program also counts the **dominant statement**, which does not.

### Experiment 1: vary n (k = 6)

| n (piasters) | Greedy (ns) | Greedy ops | DP (ms) | DP ops = n·k | DP time ratio when n doubles |
|---:|---:|---:|---:|---:|---:|
| 1,000 | 144 | 6 | 0.021 | 6,000 | – |
| 4,000 | 94 | 6 | 0.034 | 24,000 | 2.05 |
| 16,000 | 96 | 6 | 0.136 | 96,000 | 1.40 |
| 64,000 | 95 | 6 | 0.559 | 384,000 | 1.81 |
| 128,000 | 94 | 6 | 1.129 | 768,000 | 2.02 |
| 256,000 | 96 | 6 | 2.746 | 1,536,000 | 2.43 |
| 512,000 | 89 | 6 | 4.613 | 3,072,000 | 1.68 |
| 1,024,000 | 97 | 6 | 9.161 | 6,144,000 | 1.99 |

Selected rows are shown; the full data is in `results/benchmark_amount.csv`.

![time vs amount](results/time_vs_amount.png)

* **Greedy**: about 100 ns no matter how large n is. The log-log slope is **≈ 0**, which matches **O(k)**.
* **DP**: doubling n roughly doubles the time. The log-log slope is **≈ 1.0** (measured 0.95–1.04 over runs),
  which matches **O(n·k)** for fixed k. Time per basic operation stays almost constant (about 1.5 ns).
* Small amounts (n ≤ 2000) are noisy because timer and setup overhead dominate.

### Experiment 2: vary k (n = 512,000)

![time vs coins](results/time_vs_coins.png)

The linear fit gives **DP time ≈ 1.59 ms + 0.49 ms · k** with **R² = 0.97**, so the time is linear in k.
The constant part comes from allocating the tables and setting every `minCoins[x] = INF`, which does not depend on k.

*Exact numbers change from machine to machine and from run to run. The trends (flat, linear in n, linear in k) do not.*

---

## 8. Conclusion: which algorithm should the company trust?

| | Greedy | Dynamic programming |
|---|---|---|
| Time | O(k), about 0.1 µs | O(n·k), about 9 ms for 10,240 EGP |
| Space | O(k) | O(n) |
| Always optimal? | **Only for canonical coin systems** | **Yes, for any coin system** |
| Finds change whenever possible? | No (see `{200, 500}`) | Yes |

* **With today's coins `{25, 50, 100, 500, 1000, 2000}`**, greedy is **proven optimal** and is far faster,
  so it is the right choice for the machine.
* **If the coin set changes** (a new coin is added, or the machine runs out of some coins), greedy can give
  extra coins or no change at all. The machine should **re-run the canonical check** (menu option 5, which takes milliseconds).
  If the system is not canonical, it should use **DP**, which is always correct and still fast for realistic amounts.

Possible improvement: dividing all amounts and coins by the gcd (25) makes the DP table 25 times smaller and
does not change the answer.

---

**Reference:** D. Kozen and S. Zaks, "Optimal bounds for the change-making problem,"
*Theoretical Computer Science* 123 (1994) 377–388.
"# Smart-Vending-Machine" 
