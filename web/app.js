/* ==========================================================================
   Smart Vending Machine – GUI logic.
   This file only displays things: every calculation is done by the Java
   server (WebServer.java -> GreedyChangeMaker, DPChangeMaker, ...).
   ========================================================================== */

"use strict";

const DEFAULT_COINS = [25, 50, 100, 500, 1000, 2000];

const SNACKS = [
  { code: "A1", name: "Water",     price: 500,  p1: "#7fc8f8", p2: "#2f86c7", round: true },
  { code: "A2", name: "Chips",     price: 750,  p1: "#ffd166", p2: "#e0a100" },
  { code: "A3", name: "Biscuits",  price: 350,  p1: "#e8b28a", p2: "#a86a3d" },
  { code: "B1", name: "Juice",     price: 1250, p1: "#ffb36b", p2: "#e5761f", round: true },
  { code: "B2", name: "Chocolate", price: 1575, p1: "#a86d4a", p2: "#5b3320" },
  { code: "B3", name: "Peanuts",   price: 625,  p1: "#f0d08c", p2: "#b68a2c" },
  { code: "C1", name: "Croissant", price: 2225, p1: "#f6c87a", p2: "#c98a2c" },
  { code: "C2", name: "Cola",      price: 1100, p1: "#ef6f6c", p2: "#a3201d", round: true },
  { code: "C3", name: "Sandwich",  price: 3475, p1: "#9fd39a", p2: "#4f9a49" }
];

const MONEY = [25, 50, 100, 500, 1000, 2000, 5000, 10000, 20000];

const PRESETS = [
  { coins: [25, 50, 100, 500, 1000, 2000], story: "Today's Egyptian coins and notes. Can the company trust greedy?" },
  { coins: [25, 100, 125], story: "The company introduces a new 1.25 EGP coin." },
  { coins: [25, 100, 150, 500], story: "A new 1.50 EGP coin is introduced." },
  { coins: [200, 500], story: "The machine has run out of 25, 50 and 100 piaster coins." },
  { coins: [1, 3, 4], story: "The classic textbook counterexample." }
];

const TUBE_CAPACITY = 20;      // only for drawing the tube fill level
const DEFAULT_STOCK = 10;

const state = {
  coins: loadCoins(),
  stock: loadStock(),          // coin value -> number of coins in the machine
  limited: true,
  paid: 0,
  price: null,
  snack: null,
  presetsLoaded: false
};

/* ------------------------------------------------------------- utilities */

const $ = (id) => document.getElementById(id);

function h(tag, attrs, ...children) {
  const el = document.createElement(tag);
  if (attrs) {
    for (const [k, v] of Object.entries(attrs)) {
      if (v === null || v === undefined || v === false) continue;
      if (k === "class") el.className = v;
      else if (k === "style") el.setAttribute("style", v);
      else if (k.startsWith("on")) el.addEventListener(k.slice(2), v);
      else el.setAttribute(k, v);
    }
  }
  for (const c of children.flat()) {
    if (c === null || c === undefined || c === false) continue;
    el.appendChild(typeof c === "string" || typeof c === "number" ? document.createTextNode(String(c)) : c);
  }
  return el;
}

function egp(piasters) {
  return (piasters / 100).toFixed(2) + " EGP";
}

function num(n) {
  return Number(n).toLocaleString("en-US");
}

function ms(x) {
  if (x === null || x === undefined) return "–";
  if (x < 0.01) return x.toFixed(4) + " ms";
  if (x < 1) return x.toFixed(3) + " ms";
  return x.toFixed(2) + " ms";
}

/** Two decimals without showing "-0.00". */
function fixed2(x) {
  return Math.abs(x) < 0.005 ? "0.00" : x.toFixed(2);
}

function trimNumber(x) {
  return String(Math.round(x * 100) / 100);
}

function loadCoins() {
  try {
    const saved = JSON.parse(localStorage.getItem("vm-coins"));
    if (Array.isArray(saved) && saved.length && saved.every((c) => Number.isInteger(c) && c > 0)) return saved;
  } catch (e) { /* storage not available */ }
  return DEFAULT_COINS.slice();
}

function loadStock() {
  try {
    const saved = JSON.parse(localStorage.getItem("vm-stock"));
    if (saved && typeof saved === "object") return saved;
  } catch (e) { /* storage not available */ }
  return {};
}

function saveStock() {
  try { localStorage.setItem("vm-stock", JSON.stringify(state.stock)); } catch (e) { /* ignore */ }
}

/** Stock counts in the same order as state.coins (ascending), as the server expects. */
function stockList() {
  return state.coins.map((c) => state.stock[c]);
}

function ensureStock() {
  for (const c of state.coins) {
    if (!Number.isInteger(state.stock[c]) || state.stock[c] < 0) state.stock[c] = DEFAULT_STOCK;
  }
}

function saveCoins() {
  try { localStorage.setItem("vm-coins", JSON.stringify(state.coins)); } catch (e) { /* ignore */ }
}

async function api(path, params, coins) {
  const q = new URLSearchParams(params || {});
  q.set("coins", (coins || state.coins).join(","));
  const res = await fetch(path + "?" + q.toString());
  let data;
  try {
    data = await res.json();
  } catch (e) {
    throw new Error("The Java server did not answer. Is it still running?");
  }
  if (!res.ok) throw new Error(data.error || "Request failed");
  return data;
}

function showError(id, err) {
  const el = $(id);
  if (!err) { el.hidden = true; return; }
  el.textContent = err.message || String(err);
  el.hidden = false;
}

/* ------------------------------------------------------------- coins */

/** A coin (below 5 EGP) or a bank note (5 EGP and up), drawn with CSS. */
function money(value, extraClass) {
  const big = value >= 100 ? trimNumber(value / 100) : String(value);
  const unit = value >= 100 ? "EGP" : "pt";
  if (value >= 500) {
    let tier = "";
    if (value === 1000) tier = "n1000";
    else if (value === 2000) tier = "n2000";
    else if (value >= 5000 && value < 10000) tier = "n5000";
    else if (value >= 10000) tier = "nbig";
    return h("div", { class: ["note", tier, extraClass].filter(Boolean).join(" "), title: value + " piasters" },
      big, h("small", null, unit));
  }
  let kind = "";
  if (value <= 25) kind = "bronze";
  else if (value === 100) kind = "bimetal";
  else if (value > 100) kind = "gold";
  return h("div", { class: ["coin", kind, extraClass].filter(Boolean).join(" "), title: value + " piasters" },
    h("span", null, big, h("small", null, unit)));
}

/** Coins of a result: one picture per coin when there are few, otherwise "count × coin". */
function coinPile(list, opts) {
  const o = opts || {};
  const total = list.reduce((s, c) => s + c.count, 0);
  const pile = h("div", { class: "coin-pile" });
  let i = 0;
  if (total <= (o.maxSingles || 12)) {
    for (const c of list) {
      for (let j = 0; j < c.count; j++) {
        const m = money(c.value, o.animate ? "drop" : null);
        if (o.animate) m.style.animationDelay = (i++ * 70) + "ms";
        pile.appendChild(m);
      }
    }
  } else {
    for (const c of list) {
      const m = money(c.value, o.animate ? "drop" : null);
      if (o.animate) m.style.animationDelay = (i++ * 90) + "ms";
      pile.appendChild(h("div", { class: "coin-stack" }, h("span", { class: "times" }, num(c.count) + " ×"), m));
    }
  }
  return pile;
}

/* ------------------------------------------------------------- coin editor */

function renderCoinChips() {
  const box = $("coinChips");
  box.innerHTML = "";
  for (const c of state.coins) {
    box.appendChild(h("span", { class: "coin-chip" }, String(c),
      h("button", {
        type: "button", title: "Remove " + c, "aria-label": "Remove coin " + c,
        onclick: () => {
          if (state.coins.length === 1) return;
          state.coins = state.coins.filter((x) => x !== c);
          coinsChanged();
        }
      }, "×")));
  }
}

function coinsChanged() {
  state.coins.sort((a, b) => a - b);
  saveCoins();
  renderCoinChips();
  ensureStock();
  saveStock();
  renderTubes();
}

function initCoinEditor() {
  renderCoinChips();
  $("coinAddForm").addEventListener("submit", (e) => {
    e.preventDefault();
    const v = parseInt($("coinAddInput").value, 10);
    if (!Number.isInteger(v) || v <= 0 || v > 1000000) return;
    if (!state.coins.includes(v) && state.coins.length < 20) {
      state.coins.push(v);
      coinsChanged();
    }
    $("coinAddInput").value = "";
  });
  $("coinReset").addEventListener("click", () => {
    state.coins = DEFAULT_COINS.slice();
    coinsChanged();
  });
}

/* ------------------------------------------------------------- tabs */

function initTabs() {
  document.querySelectorAll(".tab").forEach((tab) => {
    tab.addEventListener("click", () => {
      document.querySelectorAll(".tab").forEach((t) => t.classList.toggle("active", t === tab));
      document.querySelectorAll(".panel").forEach((p) => p.classList.toggle("active", p.id === "tab-" + tab.dataset.tab));
      if (tab.dataset.tab === "safe" && !state.presetsLoaded) loadPresets();
    });
  });
}

/* ------------------------------------------------------------- machine */

function lcd(top, bottom, alert) {
  $("lcdTop").textContent = top;
  $("lcdBottom").textContent = bottom;
  $("lcd").classList.toggle("alert", !!alert);
}

function lcdIdle() {
  const priceText = state.price === null ? "SELECT A SNACK"
    : (state.snack ? state.snack.code + " " + state.snack.name.toUpperCase() + " " : "PRICE ") + egp(state.price);
  lcd(priceText, "PAID " + egp(state.paid));
}

function initMachine() {
  const grid = $("snackGrid");
  for (const s of SNACKS) {
    grid.appendChild(h("button", {
      class: "snack", type: "button", "data-code": s.code,
      onclick: () => selectSnack(s)
    },
      h("div", { class: "snack-pack" + (s.round ? " round" : ""), style: `--p1:${s.p1};--p2:${s.p2}` }, s.code),
      h("div", { class: "snack-name" }, s.name),
      h("div", { class: "snack-price" }, egp(s.price))));
  }

  const mb = $("moneyButtons");
  for (const v of MONEY) {
    mb.appendChild(h("button", {
      class: "money-btn", type: "button", title: "Insert " + egp(v),
      onclick: () => { state.paid += v; updatePaid(); }
    }, money(v)));
  }

  $("priceInput").addEventListener("input", () => {
    const v = parseInt($("priceInput").value, 10);
    state.price = Number.isInteger(v) && v >= 0 ? v : null;
    state.snack = null;
    document.querySelectorAll(".snack").forEach((b) => b.classList.remove("selected"));
    $("selectedSnack").textContent = state.price === null ? "Click a snack in the machine, or type a price."
      : "Custom price: " + egp(state.price);
    lcdIdle();
  });

  $("clearPaid").addEventListener("click", () => { state.paid = 0; updatePaid(); });
  $("buyButton").addEventListener("click", buy);
  lcdIdle();
}

/* ------------------------------------------------------------- coin tubes */

function renderTubes(flashValues) {
  const box = $("tubes");
  if (!box) return;
  box.innerHTML = "";
  box.classList.toggle("off", !state.limited);
  for (let i = state.coins.length - 1; i >= 0; i--) {
    const c = state.coins[i];
    const n = state.stock[c];
    const pct = Math.min(100, 100 * n / TUBE_CAPACITY);
    const tube = h("div", {
      class: "tube" + (n === 0 ? " low" : "") + (flashValues && flashValues.includes(c) ? " flash" : ""),
      title: n + " coins of " + c + " piasters"
    },
      money(c),
      h("div", { class: "tube-glass" }, h("div", { class: "tube-fill" + (n === 0 ? " empty" : ""), style: "height:" + pct + "%" })),
      h("div", { class: "tube-count" }, String(n)),
      h("div", { class: "tube-btns" },
        h("button", { type: "button", title: "One coin less", onclick: () => setStock(c, n - 1) }, "−"),
        h("button", { type: "button", title: "One coin more", onclick: () => setStock(c, n + 1) }, "+")));
    box.appendChild(tube);
  }
}

function setStock(coin, n) {
  state.stock[coin] = Math.max(0, Math.min(1000, n));
  saveStock();
  renderTubes();
}

function setExactLamp(on) {
  $("exactLamp").classList.toggle("on", on);
}

function initTubes() {
  ensureStock();
  saveStock();
  renderTubes();
  $("limitedToggle").addEventListener("change", (e) => {
    state.limited = e.target.checked;
    $("tubesNote").textContent = state.limited
      ? "Change is paid only from these tubes, and the DP never uses more coins than a tube holds. The money you insert goes to the cash box."
      : "Limited stock is off: the machine behaves as if it had unlimited coins of every type.";
    setExactLamp(false);
    renderTubes();
  });
  $("refillTubes").addEventListener("click", () => {
    for (const c of state.coins) state.stock[c] = Math.max(state.stock[c], DEFAULT_STOCK);
    saveStock(); setExactLamp(false); renderTubes(); lcdIdle();
  });
  $("noSmallCoins").addEventListener("click", () => {
    for (const c of state.coins) if (c < 500) state.stock[c] = 0;
    saveStock(); renderTubes();
  });
  $("emptyTubes").addEventListener("click", () => {
    for (const c of state.coins) state.stock[c] = 0;
    saveStock(); renderTubes();
  });
}

function selectSnack(s) {
  state.snack = s;
  state.price = s.price;
  $("priceInput").value = s.price;
  document.querySelectorAll(".snack").forEach((b) => b.classList.toggle("selected", b.dataset.code === s.code));
  $("selectedSnack").textContent = s.code + " · " + s.name + " · " + egp(s.price) + " (" + s.price + " piasters)";
  lcdIdle();
}

function updatePaid() {
  $("paidText").textContent = egp(state.paid);
  $("paidPiasters").textContent = "(" + num(state.paid) + " pt)";
  lcdIdle();
}

async function buy() {
  showError("buyError", null);
  if (state.price === null) {
    lcd("SELECT A SNACK FIRST", "PAID " + egp(state.paid), true);
    return;
  }
  if (state.paid < state.price) {
    lcd("INSERT " + egp(state.price - state.paid) + " MORE", "PAID " + egp(state.paid), true);
    return;
  }
  const btn = $("buyButton");
  btn.disabled = true;
  try {
    const params = { price: state.price, paid: state.paid };
    if (state.limited) params.stock = stockList().join(",");
    const d = await api("/api/sell", params);
    const name = state.snack ? state.snack.name : "Item";
    const slot = $("dispensed");
    slot.classList.remove("pop");
    void slot.offsetWidth;            // restart the animation

    $("trayArea").hidden = false;
    const v = $("buyVerdict");
    v.className = "verdict " + d.verdict.type;
    v.textContent = "Change " + egp(d.change) + " (" + num(d.change) + " pt). " + d.verdict.text;
    setTrayTitles(d.limited);

    if (d.exactChangeOnly || !d.dp.found) {
      // the sale is refused: no snack, money back, stock unchanged
      lcd("EXACT CHANGE ONLY", "MONEY RETURNED " + egp(d.paid), true);
      setExactLamp(true);
      slot.textContent = "↩ " + egp(d.paid) + " returned";
      slot.classList.add("pop");
      fillTray("greedy", d.greedy, false, true);
      fillTray("dp", d.dp, false, true);
    } else {
      lcd("THANK YOU! CHANGE " + egp(d.change), "PAID " + egp(d.paid) + " · PRICE " + egp(d.price));
      setExactLamp(false);
      slot.textContent = "▼ " + name + " ▼";
      slot.classList.add("pop");
      const impossible = d.verdict.type === "impossible";
      fillTray("greedy", d.greedy, impossible);
      fillTray("dp", d.dp, impossible);
      if (d.limited) {
        const changed = [];
        d.stockAfter.forEach((n, i) => {
          const c = state.coins[i];
          if (state.stock[c] !== n) changed.push(c);
          state.stock[c] = n;
        });
        saveStock();
        renderTubes(changed);
      }
    }
    state.paid = 0;
    $("paidText").textContent = egp(0);
    $("paidPiasters").textContent = "(0 pt)";
  } catch (e) {
    showError("buyError", e);
    lcd("ERROR", e.message.toUpperCase(), true);
  } finally {
    btn.disabled = false;
  }
}

function setTrayTitles(limited) {
  document.querySelector(".tray-greedy .tag").textContent = limited ? "Greedy · limited stock" : "Greedy";
  document.querySelector(".tray-dp .tag").textContent = limited ? "DP · limited stock (used by the machine)" : "Dynamic programming";
}

function fillTray(which, r, impossible, exactChange) {
  const tray = $(which + "Tray");
  tray.innerHTML = "";
  if (!r.found) {
    let text = "No change returned! The algorithm got stuck.";
    if (impossible) text = "No combination of these coins makes this amount.";
    if (exactChange) text = which === "dp"
      ? "Not possible with the coins in the tubes → EXACT CHANGE ONLY."
      : "Could not make it either.";
    tray.appendChild(h("div", { class: "tray-empty" }, text));
    $(which + "Count").textContent = "—";
  } else if (r.amount === 0) {
    tray.appendChild(h("div", { class: "muted" }, "Exact payment, so no change is needed."));
    $(which + "Count").textContent = "0 coins";
  } else {
    const pile = coinPile(r.coins, { animate: true, maxSingles: 15 });
    while (pile.firstChild) tray.appendChild(pile.firstChild);
    $(which + "Count").textContent = r.totalCoins + (r.totalCoins === 1 ? " coin" : " coins");
  }
  $(which + "Foot").textContent = "steps = " + num(r.ops) + " · " + ms(r.ms) + " · " + r.complexity;
}

/* ------------------------------------------------------------- compare */

function initCompare() {
  $("compareForm").addEventListener("submit", (e) => { e.preventDefault(); runCompare(); });
  document.querySelectorAll("[data-amount]").forEach((b) => b.addEventListener("click", () => {
    $("compareAmount").value = b.dataset.amount;
    runCompare();
  }));
}

async function runCompare() {
  showError("compareError", null);
  try {
    const d = await api("/api/change", { amount: $("compareAmount").value });
    $("compareOut").hidden = false;
    const v = $("compareVerdict");
    v.className = "verdict " + d.verdict.type;
    v.textContent = num(d.amount) + " piasters (" + egp(d.amount) + "): " + d.verdict.text;
    const cards = $("compareCards");
    cards.innerHTML = "";
    cards.appendChild(algoCard("greedy", "Greedy", "tag-greedy", d.greedy));
    cards.appendChild(algoCard("dp", "DP · tabulation", "tag-dp", d.dp));
    cards.appendChild(algoCard("memo", "DP · memoization", "tag-memo", d.memo));
  } catch (e) {
    showError("compareError", e);
  }
}

function algoCard(cls, title, tagCls, r) {
  if (!r) {
    return h("div", { class: "card algo-card " + cls },
      h("span", { class: "tag " + tagCls }, title),
      h("p", { class: "muted", style: "margin-top:.8rem" },
        "Skipped: the amount is too large for the recursive version (it would need too deep a call stack)."));
  }
  return h("div", { class: "card algo-card " + cls },
    h("span", { class: "tag " + tagCls }, title),
    r.found
      ? h("div", { class: "big" }, String(r.totalCoins), h("small", null, r.totalCoins === 1 ? " coin" : " coins"))
      : h("div", { class: "big", style: "color:var(--bad)" }, "No answer"),
    r.found && r.amount > 0 ? coinPile(r.coins, { animate: true, maxSingles: 10 })
      : h("div", { class: "coin-pile muted" }, r.found ? "No change needed." : "Got stuck and returned no change."),
    h("div", { class: "metrics" },
      metric("Steps", num(r.ops)),
      metric("Time", ms(r.ms)),
      metric("Theory", r.complexity)));
}

function metric(label, value) {
  return h("div", null, h("div", { class: "metric-label" }, label), h("div", { class: "metric-value" }, value));
}

/* ------------------------------------------------------------- DP table */

function initTable() {
  $("tableForm").addEventListener("submit", (e) => { e.preventDefault(); runTable(); });
}

async function runTable() {
  showError("tableError", null);
  try {
    const d = await api("/api/table", { amount: $("tableAmount").value });
    const body = $("dpTable").querySelector("tbody");
    body.innerHTML = "";
    const frag = document.createDocumentFragment();
    for (const r of d.rows) {
      frag.appendChild(h("tr", { class: r.onPath ? "on-path" : null },
        h("td", null, num(r.x)),
        r.min === null ? h("td", { class: "inf" }, "∞") : h("td", null, String(r.min)),
        h("td", { class: r.last === null ? "inf" : null }, r.last === null ? "–" : String(r.last)),
        h("td", { class: r.from === null ? "inf" : null }, r.from === null ? "–" : num(r.from))));
    }
    body.appendChild(frag);

    const notes = [];
    if (d.gcd > 1) notes.push("only multiples of " + d.gcd + " shown (" + num(d.hiddenRows) + " other rows are ∞)");
    if (d.truncated) notes.push("long table shortened, path rows kept");
    $("tableNote").textContent = notes.join(" · ");

    const box = $("tablePath");
    box.innerHTML = "";
    box.hidden = false;
    if (!d.result.found) {
      box.appendChild(h("div", { class: "verdict impossible" },
        "minCoins[" + d.amount + "] = ∞, so this amount cannot be made with these coins."));
      return;
    }
    box.appendChild(h("h3", null, "Reconstruction: follow lastCoin back from " + num(d.amount)));
    const chain = h("div", { class: "path-chain" }, h("span", { class: "path-node" }, num(d.amount)));
    for (const s of d.path) {
      chain.appendChild(h("span", { class: "path-arrow" }, "−", money(s.coin), "→"));
      chain.appendChild(h("span", { class: "path-node" }, num(s.next)));
    }
    box.appendChild(chain);
    box.appendChild(h("p", null, h("strong", null, d.result.totalCoins + " coins: "), d.result.breakdown));
    box.appendChild(h("p", { class: "muted small" }, "The table was filled with " + num(d.result.ops) +
      " coin checks = n × k = " + num(d.amount) + " × " + state.coins.length + "."));
  } catch (e) {
    showError("tableError", e);
  }
}

/* ------------------------------------------------------------- is greedy safe? */

function renderCheck(d, compact) {
  const box = h("div");
  if (d.canonical) {
    box.appendChild(h("div", { class: "badge-big ok" }, "✔ PROVED SAFE: greedy is optimal for every amount"));
  } else if (d.counterexample) {
    box.appendChild(h("div", { class: "badge-big bad" },
      "✘ NOT SAFE: greedy is wrong at " + num(d.counterexample.amount) + " pt"));
  } else {
    box.appendChild(h("div", { class: "badge-big unknown" },
      "? No counterexample up to " + num(d.checkedUpTo) + " (not a proof)"));
  }
  if (!compact) {
    box.appendChild(h("div", { class: "facts" },
      fact(String(d.gcd), "gcd of coins"),
      d.theoremApplies ? fact(num(d.bound), "Kozen–Zaks bound") : fact("no", "theorem applies"),
      fact(num(d.checkedUpTo), "amounts checked up to"),
      fact(ms(d.ms), "time to check")));
    if (!d.theoremApplies) {
      box.appendChild(h("p", { class: "muted small" }, "The smallest coin is not the gcd, so after dividing by the gcd there is no 1-coin and the theorem cannot be used. The program only searched up to the limit."));
    } else if (d.canonical) {
      box.appendChild(h("p", { class: "muted small" }, "Every amount below the bound gives the same number of coins with greedy and with DP. By the theorem, no larger counterexample can exist."));
    }
  }
  if (d.counterexample) {
    const c = d.counterexample;
    box.appendChild(h("div", { class: "ce-compare" },
      ceSide("Greedy", "tag-greedy", c.greedy),
      ceSide("Optimal (DP)", "tag-dp", c.dp)));
  }
  return box;
}

function fact(value, label) {
  return h("div", { class: "fact" }, h("b", null, value), h("span", null, label));
}

function ceSide(title, tagCls, r) {
  return h("div", { class: "ce-side" },
    h("span", { class: "tag " + tagCls }, title), " ",
    h("strong", null, r.found ? r.totalCoins + " coins" : "stuck: no change"),
    r.found ? coinPile(r.coins, { maxSingles: 8 }) : h("div", { class: "coin-pile tray-empty", style: "margin-top:.5rem" }, "Returned nothing."));
}

function initSafe() {
  $("checkCurrent").addEventListener("click", async () => {
    const out = $("checkOut");
    out.hidden = false;
    out.innerHTML = "";
    out.appendChild(h("span", { class: "spinner" }));
    try {
      const d = await api("/api/check");
      out.innerHTML = "";
      out.appendChild(h("p", { class: "muted" }, "Coins: " + d.coins.join(", ")));
      out.appendChild(renderCheck(d, false));
    } catch (e) {
      out.innerHTML = "";
      out.appendChild(h("div", { class: "error" }, e.message));
    }
  });
}

async function loadPresets() {
  state.presetsLoaded = true;
  const grid = $("presetGrid");
  grid.innerHTML = "";
  for (const p of PRESETS) {
    const body = h("div", null, h("span", { class: "spinner" }));
    grid.appendChild(h("div", { class: "card preset" },
      h("div", { class: "preset-coins" }, "{ " + p.coins.join(", ") + " }"),
      h("div", { class: "story" }, p.story),
      body,
      h("div", { class: "preset-foot" },
        h("button", {
          class: "btn btn-small btn-ghost", type: "button",
          onclick: () => { state.coins = p.coins.slice(); coinsChanged(); }
        }, "Use these coins"))));
    api("/api/check", {}, p.coins)
      .then((d) => { body.innerHTML = ""; body.appendChild(renderCheck(d, true)); })
      .catch((e) => { body.innerHTML = ""; body.appendChild(h("div", { class: "error" }, e.message)); });
  }
}

/* ------------------------------------------------------------- why DP */

function initWhy() {
  $("whyForm").addEventListener("submit", (e) => { e.preventDefault(); runWhy(); });
  document.querySelectorAll("[data-why]").forEach((b) => b.addEventListener("click", () => {
    $("whyAmount").value = b.dataset.why;
    runWhy();
  }));
}

async function runWhy() {
  showError("whyError", null);
  const btn = $("whyForm").querySelector("button[type=submit]");
  btn.disabled = true;
  try {
    const d = await api("/api/overlap", { amount: $("whyAmount").value });
    $("whyOut").hidden = false;
    const rows = [
      { cls: "naive", name: "Naive recursion", sub: "no table, exponential", ops: d.naive.ops, ms: d.naive.ms, unit: "calls", gaveUp: d.naive.gaveUp },
      { cls: "memo", name: "Memoized (top-down)", sub: "O(n·k)", ops: d.memo.ops, ms: d.memo.ms, unit: "coin checks" },
      { cls: "tab", name: "Tabulation (bottom-up)", sub: "O(n·k)", ops: d.tab.ops, ms: d.tab.ms, unit: "coin checks" }
    ];
    const max = Math.max(...rows.map((r) => r.ops), 1);
    const bars = $("whyBars");
    bars.innerHTML = "";
    const fills = [];
    for (const r of rows) {
      const fill = h("div", { class: "bar-fill " + r.cls });
      const label = r.gaveUp
        ? "> " + num(d.naive.limit) + " calls, gave up (" + ms(r.ms) + ")"
        : num(r.ops) + " " + r.unit + " · " + ms(r.ms);
      bars.appendChild(h("div", { class: "bar-row" },
        h("div", { class: "bar-name" }, r.name, h("small", null, r.sub)),
        h("div", { class: "bar-track" }, fill, h("span", { class: "bar-label" }, label))));
      // log scale, otherwise the DP bars would be invisible next to naive recursion
      fills.push([fill, Math.max(2, 100 * Math.log10(r.ops + 1) / Math.log10(max + 1))]);
    }
    requestAnimationFrame(() => fills.forEach(([f, w]) => { f.style.width = w + "%"; }));
    $("whyNote").textContent = "Bar length uses a logarithmic scale. Answer for " + num(d.amount) + " pt: " +
      (d.answer.found ? d.answer.breakdown + " (" + d.answer.totalCoins + " coins)" : "no solution") +
      ". Memoization only visits the amounts it needs; tabulation fills every x from 1 to n.";
  } catch (e) {
    showError("whyError", e);
  } finally {
    btn.disabled = false;
  }
}

/* ------------------------------------------------------------- step-by-step DP */

const player = {
  data: null,      // answer of /api/trace
  steps: [],       // the steps shown (maybe without "too big" checks)
  index: 0,        // how many steps have been applied
  timer: null
};

function initStepPlayer() {
  $("stepForm").addEventListener("submit", (e) => { e.preventDefault(); loadSteps(); });
  $("hideTooBig").addEventListener("change", () => { if (player.data) prepareSteps(); });
  $("stepReset").addEventListener("click", () => { stopPlay(); showStep(0); });
  $("stepBack").addEventListener("click", () => { stopPlay(); showStep(player.index - 1); });
  $("stepNext").addEventListener("click", () => { stopPlay(); showStep(player.index + 1); });
  $("stepEnd").addEventListener("click", () => { stopPlay(); showStep(player.steps.length); });
  $("stepPlay").addEventListener("click", () => { player.timer ? stopPlay() : startPlay(); });
  $("stepSpeed").addEventListener("input", () => { if (player.timer) { stopPlay(); startPlay(); } });
}

async function loadSteps() {
  showError("stepError", null);
  stopPlay();
  try {
    player.data = await api("/api/trace", { amount: $("stepAmount").value });
    $("stepPlayer").hidden = false;
    prepareSteps();
  } catch (e) {
    showError("stepError", e);
  }
}

function prepareSteps() {
  const hide = $("hideTooBig").checked;
  player.steps = player.data.steps.filter((st) => !(hide && st.type === "check" && st.tooBig));
  const d = player.data;
  const notes = [];
  if (d.gcd > 1) notes.push("Only multiples of " + d.gcd + " are shown: no coin combination makes the other amounts, so they stay ∞.");
  if (hide) notes.push("Coins bigger than x are hidden, but the Java loop still checks them (" + num(d.totalChecks) + " checks in total = n × k).");
  else notes.push("The Java loop makes " + num(d.totalChecks) + " checks in total (n × k).");
  $("stepNote").textContent = notes.join(" ");
  stopPlay();
  showStep(0);
}

function startPlay() {
  if (player.index >= player.steps.length) showStep(0);
  const speed = Number($("stepSpeed").value);           // 1 (slow) .. 10 (fast)
  const delay = Math.round(1400 / Math.pow(1.45, speed - 1));
  $("stepPlay").textContent = "❚❚ Pause";
  player.timer = setInterval(() => {
    if (player.index >= player.steps.length) { stopPlay(); return; }
    showStep(player.index + 1);
  }, delay);
}

function stopPlay() {
  if (player.timer) clearInterval(player.timer);
  player.timer = null;
  $("stepPlay").textContent = "▶ Play";
}

/** Rebuilds the table after the first 'index' steps (so Back works too). */
function showStep(index) {
  const d = player.data;
  const steps = player.steps;
  player.index = Math.max(0, Math.min(index, steps.length));

  const value = {};        // x -> current minCoins (null = ∞)
  const last = {};         // x -> last coin
  const done = new Set([0]);
  const working = new Set();
  value[0] = 0;
  for (let i = 0; i < player.index; i++) {
    const st = steps[i];
    if (st.type === "check") {
      working.add(st.x);
      if (!(st.x in value)) value[st.x] = null;
      if (st.improved) { value[st.x] = st.candidate; last[st.x] = st.coin; }
    } else {
      done.add(st.x);
      value[st.x] = st.value;
      last[st.x] = st.last;
    }
  }
  const cur = player.index > 0 ? steps[player.index - 1] : null;

  // coin chips: which coin is being tried
  const coinBox = $("stepCoins");
  coinBox.innerHTML = "";
  coinBox.appendChild(h("span", null, "Coins:"));
  for (const c of d.coins) {
    let cls = "step-coin";
    if (cur && cur.type === "check" && cur.coin === c) cls += cur.tooBig ? " active skip" : " active";
    coinBox.appendChild(h("span", { class: cls }, String(c)));
  }

  // explanation of the current step
  $("stepExplain").innerHTML = "";
  $("stepExplain").appendChild(explainStep(cur, d));

  // when the table is complete, mark the cells on the reconstruction path
  const onPath = new Set();
  if (player.index === steps.length && d.result.found) {
    let x = d.amount;
    while (x > 0 && last[x]) { onPath.add(x); x -= last[x]; }
    onPath.add(0);
  }

  // the cells
  const grid = $("stepGrid");
  grid.innerHTML = "";
  for (const x of d.cells) {
    const started = x in value;
    let cls = "cell";
    if (done.has(x)) cls += value[x] === null ? " done inf" : " done";
    else if (working.has(x)) cls += value[x] === null ? " working inf" : " working";
    if (cur && cur.x === x) cls += " current";
    if (cur && cur.type === "check" && cur.from === x && !cur.tooBig) cls += " source";
    if (cur && cur.type === "check" && cur.improved && cur.x === x) cls += " improved";
    if (onPath.has(x)) cls += " path";
    const v = !started ? "·" : value[x] === null ? "∞" : String(value[x]);
    grid.appendChild(h("div", { class: cls },
      h("div", { class: "cell-x" }, "x = " + x),
      h("div", { class: "cell-v" }, v),
      h("div", { class: "cell-l" }, last[x] !== undefined && last[x] !== null ? "last " + last[x] : "")));
  }

  $("stepCounter").textContent = "Step " + player.index + " / " + steps.length;
  $("stepBack").disabled = player.index === 0;
  $("stepReset").disabled = player.index === 0;
  $("stepNext").disabled = player.index === steps.length;
  $("stepEnd").disabled = player.index === steps.length;
}

function explainStep(st, d) {
  const mono = (t) => h("span", { class: "mono" }, t);
  if (!st) {
    return h("div", null, mono("minCoins[0] = 0"), " is the base case: no coins are needed for 0. Press ",
      h("strong", null, "Play"), " or ", h("strong", null, "Step"), " to fill the rest of the table from left to right.");
  }
  if (st.type === "done") {
    if (st.value === null) {
      return h("div", null, "All coins tried for x = " + st.x + ": nothing works, so ", mono("minCoins[" + st.x + "] = ∞"), ".");
    }
    const end = player.index === player.steps.length;
    return h("div", null, "All coins tried for x = " + st.x + " → ",
      mono("minCoins[" + st.x + "] = " + st.value), ", ", mono("lastCoin[" + st.x + "] = " + st.last), " ",
      h("span", { class: "good" }, "✔"),
      end ? h("span", null, " Table complete. Answer for " + num(d.amount) + " pt: ",
        h("strong", null, d.result.found ? d.result.breakdown + " (" + d.result.totalCoins + " coins)" : "no solution"),
        d.result.found ? ". Highlighted cells: the path back through lastCoin." : ".") : null);
  }
  const before = st.before === null ? "∞" : String(st.before);
  if (st.tooBig) {
    return h("div", null, "x = " + st.x + ", try coin " + st.coin + ": it is bigger than " + st.x + " → ",
      h("span", { class: "keep" }, "skip"), ".");
  }
  if (st.candidate === null) {
    return h("div", null, "x = " + st.x + ", try coin " + st.coin + ": ", mono("minCoins[" + st.from + "] = ∞"),
      " (that amount cannot be made) → ", h("span", { class: "keep" }, "skip"), ".");
  }
  const calc = "1 + minCoins[" + st.from + "] = 1 + " + (st.candidate - 1) + " = " + st.candidate;
  if (st.improved) {
    return h("div", null, "x = " + st.x + ", try coin " + st.coin + ": ", mono(calc), " < " + before + " → ",
      h("span", { class: "good" }, "new best"), ", ", mono("minCoins[" + st.x + "] = " + st.candidate), ".");
  }
  return h("div", null, "x = " + st.x + ", try coin " + st.coin + ": ", mono(calc), " ≥ " + before + " → ",
    h("span", { class: "keep" }, "keep " + before), ".");
}

/* ------------------------------------------------------------- benchmark */

function initBench() {
  $("benchQuick").addEventListener("click", () => runBench(true));
  $("benchFull").addEventListener("click", () => runBench(false));
}

async function runBench(quick) {
  showError("benchError", null);
  const buttons = [$("benchQuick"), $("benchFull")];
  buttons.forEach((b) => { b.disabled = true; });
  $("benchSpinner").hidden = false;
  $("benchStatus").textContent = quick ? "Running… (a few seconds)" : "Running… (about 10–20 seconds)";
  try {
    const d = await api("/api/benchmark", { quick: quick ? 1 : 0 });
    $("benchOut").hidden = false;
    $("statG").textContent = fixed2(d.greedySlope);
    $("statD").textContent = fixed2(d.dpSlope);
    $("statR").textContent = d.fitR2.toFixed(3);
    $("statFit").textContent = "time ≈ " + d.fitA.toFixed(2) + " + " + d.fitB.toFixed(2) + "·k ms";

    drawChart($("chartN"), {
      xLog: true, yLog: true, xLabel: "amount n (piasters)", yLabel: "time (ms)",
      series: [
        { name: "DP  O(n·k)", color: "#2a6fdb", points: d.amounts.map((p) => ({ x: p.n, y: p.dpMs })) },
        { name: "Greedy  O(k)", color: "#e07b39", points: d.amounts.map((p) => ({ x: p.n, y: p.greedyNs / 1e6 })) }
      ]
    });
    const kMax = d.coinRows.length;
    drawChart($("chartK"), {
      xLog: false, yLog: false, xLabel: "number of coin types k  (n = " + num(d.coinsN) + ")", yLabel: "DP time (ms)",
      series: [
        { name: "DP measured", color: "#2a6fdb", noLine: true, points: d.coinRows.map((p) => ({ x: p.k, y: p.dpMs })) },
        { name: "linear fit", color: "#9a9384", dash: "6 5", noMarkers: true,
          points: [{ x: 1, y: d.fitA + d.fitB }, { x: kMax, y: d.fitA + d.fitB * kMax }] }
      ]
    });

    const body = $("benchTable").querySelector("tbody");
    body.innerHTML = "";
    let prev = null;
    for (const p of d.amounts) {
      body.appendChild(h("tr", null,
        h("td", null, num(p.n)),
        h("td", null, p.greedyNs.toFixed(1)),
        h("td", null, String(p.greedyOps)),
        h("td", null, p.dpMs.toFixed(3)),
        h("td", null, num(p.dpOps)),
        h("td", null, prev ? (p.dpMs / prev).toFixed(2) : "–")));
      prev = p.dpMs;
    }
    $("benchStatus").textContent = "Done. Timings depend on your computer, but the trends should not.";
  } catch (e) {
    showError("benchError", e);
    $("benchStatus").textContent = "";
  } finally {
    buttons.forEach((b) => { b.disabled = false; });
    $("benchSpinner").hidden = true;
  }
}

/* ------------------------------------------------------------- SVG charts */

const SVGNS = "http://www.w3.org/2000/svg";

function s(tag, attrs, text) {
  const el = document.createElementNS(SVGNS, tag);
  for (const [k, v] of Object.entries(attrs || {})) el.setAttribute(k, v);
  if (text !== undefined) el.textContent = text;
  return el;
}

function niceStep(range, count) {
  const raw = range / count;
  const p = Math.pow(10, Math.floor(Math.log10(raw)));
  const f = raw / p;
  return (f < 1.5 ? 1 : f < 3 ? 2 : f < 7 ? 5 : 10) * p;
}

function tickText(v, log) {
  if (log) {
    if (v >= 1e6) return v / 1e6 + "M";
    if (v >= 1e3) return v / 1e3 + "k";
    if (v >= 1) return String(v);
    return "1e" + Math.round(Math.log10(v));
  }
  return String(Math.round(v * 100) / 100);
}

/** Small line/scatter chart with optional log axes, drawn as SVG. */
function drawChart(svg, o) {
  svg.innerHTML = "";
  const W = 560, H = 340, L = 64, R = 18, T = 16, B = 50;
  const pts = o.series.flatMap((sr) => sr.points);
  const xs = pts.map((p) => p.x), ys = pts.map((p) => p.y).filter((y) => y > 0);

  function axis(values, log, padZero) {
    let lo = Math.min(...values), hi = Math.max(...values);
    if (log) {
      lo = Math.pow(10, Math.floor(Math.log10(lo)));
      hi = Math.pow(10, Math.ceil(Math.log10(hi)));
      const ticks = [];
      for (let t = lo; t <= hi * 1.0001; t *= 10) ticks.push(t);
      return { lo, hi, ticks, f: (v) => (Math.log10(v) - Math.log10(lo)) / (Math.log10(hi) - Math.log10(lo)) };
    }
    if (padZero) lo = 0;
    const step = niceStep(hi - lo || 1, 6);
    lo = Math.floor(lo / step) * step;
    hi = Math.ceil(hi / step) * step;
    const ticks = [];
    for (let t = lo; t <= hi + step / 2; t += step) ticks.push(t);
    return { lo, hi, ticks, f: (v) => (v - lo) / (hi - lo || 1) };
  }

  const ax = axis(xs, o.xLog, false);
  const ay = axis(ys, o.yLog, true);
  const X = (v) => L + ax.f(v) * (W - L - R);
  const Y = (v) => H - B - ay.f(v) * (H - T - B);

  for (const t of ay.ticks) {
    svg.appendChild(s("line", { x1: L, x2: W - R, y1: Y(t), y2: Y(t), class: "grid" }));
    svg.appendChild(s("text", { x: L - 8, y: Y(t) + 4, "text-anchor": "end" }, tickText(t, o.yLog)));
  }
  for (const t of ax.ticks) {
    svg.appendChild(s("line", { x1: X(t), x2: X(t), y1: T, y2: H - B, class: "grid" }));
    svg.appendChild(s("text", { x: X(t), y: H - B + 16, "text-anchor": "middle" }, tickText(t, o.xLog)));
  }
  svg.appendChild(s("line", { x1: L, x2: W - R, y1: H - B, y2: H - B, class: "axis" }));
  svg.appendChild(s("line", { x1: L, x2: L, y1: T, y2: H - B, class: "axis" }));
  svg.appendChild(s("text", { x: (L + W - R) / 2, y: H - 10, "text-anchor": "middle", class: "axis-title" }, o.xLabel));
  svg.appendChild(s("text", { x: 14, y: (T + H - B) / 2, "text-anchor": "middle", class: "axis-title",
    transform: `rotate(-90 14 ${(T + H - B) / 2})` }, o.yLabel));

  o.series.forEach((sr, i) => {
    const valid = sr.points.filter((p) => p.y > 0 || !o.yLog);
    if (!sr.noLine) {
      svg.appendChild(s("polyline", {
        points: valid.map((p) => X(p.x) + "," + Y(p.y)).join(" "),
        fill: "none", stroke: sr.color, "stroke-width": 2.5, "stroke-dasharray": sr.dash || "none",
        "stroke-linejoin": "round", "stroke-linecap": "round"
      }));
    }
    if (!sr.noMarkers) {
      for (const p of valid) {
        const c = s("circle", { cx: X(p.x), cy: Y(p.y), r: 4.5, fill: sr.color, stroke: "#fff", "stroke-width": 1.5 });
        c.appendChild(s("title", {}, sr.name + ": x = " + num(p.x) + ", " + p.y.toPrecision(3) + " ms"));
        svg.appendChild(c);
      }
    }
    // legend
    const ly = T + 12 + i * 20;
    svg.appendChild(s("rect", { x: L + 12, y: ly - 9, width: 16, height: 4, rx: 2, fill: sr.color }));
    svg.appendChild(s("text", { x: L + 34, y: ly - 3, style: "fill:#1c2230;font-weight:600" }, sr.name));
  });
}

/* ------------------------------------------------------------- start */

document.addEventListener("DOMContentLoaded", () => {
  initCoinEditor();
  initTabs();
  initMachine();
  initTubes();
  initCompare();
  initTable();
  initStepPlayer();
  initSafe();
  initWhy();
  initBench();
});
