"use strict";

const view = document.getElementById("view");
const dialog = document.getElementById("dialog");
const accountButton = document.getElementById("account");
const MAX_SEATS = 6;
let user = null;
let timers = [];
let visit = 0; // goes up on every page change, so a slow response cannot draw over a newer page

// ---------- helpers ----------
const esc = (v) => String(v).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
const rupees = (n) => "₹" + n.toLocaleString("en-IN");
const ZONE = { timeZone: "Asia/Kolkata" };
const dayKey = (d) => new Date(d).toLocaleDateString("en-CA", ZONE);
const time = (d) => new Date(d).toLocaleTimeString("en-IN", { ...ZONE, hour: "numeric", minute: "2-digit" });
const day = (d) => new Date(d).toLocaleDateString("en-IN", { ...ZONE, weekday: "short", day: "numeric", month: "short" });
const clock = (s) => Math.floor(s / 60) + ":" + String(s % 60).padStart(2, "0");

function toast(message) {
  const el = document.getElementById("toast");
  el.textContent = message;
  el.classList.add("on");
  clearTimeout(toast.timer);
  toast.timer = setTimeout(() => el.classList.remove("on"), 4500);
}

async function api(path, body) {
  const options = { headers: {} };
  if (body !== undefined) {
    options.method = "POST";
    options.headers["Content-Type"] = "application/json";
    const token = document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]+)/);
    if (token) options.headers["X-XSRF-TOKEN"] = decodeURIComponent(token[1]);
    options.body = JSON.stringify(body);
  }
  let res;
  try {
    res = await fetch("/api" + path, options);
  } catch {
    throw new Error("The server could not be reached. Check your connection and try again.");
  }
  const data = (res.headers.get("content-type") || "").includes("json") ? await res.json() : null;
  if (!res.ok) {
    const error = new Error((data && data.message) || "Something went wrong (" + res.status + "). Reload the page and try again.");
    error.status = res.status;
    throw error;
  }
  return data;
}

// ---------- account ----------
function showAccount() {
  accountButton.textContent = user ? "Log out " + user.name : "Log in";
}

accountButton.onclick = async () => {
  if (!user) return void askLogin().then((ok) => ok && route());
  try { await api("/auth/logout", {}); } catch (e) { return toast(e.message); }
  await loadUser();
  toast("Logged out");
  route();
};

async function loadUser() {
  try { user = await api("/auth/me"); } catch { user = null; }
  showAccount();
}

/** Resolves true once logged in, false if the dialog is closed. */
function askLogin() {
  return new Promise((resolve) => {
    let signup = false;
    let done = false;
    const draw = () => {
      dialog.innerHTML = `
        <h2>Continue as a guest</h2>
        <p class="soft">No sign-up needed. Guest bookings stay in this browser session.</p>
        <button class="btn gold" id="guest" type="button">Continue as guest</button>
        <hr style="margin:24px 0;border:0;border-top:1px solid var(--line)">
        <form>
          ${signup ? '<label>Name<input name="name" required maxlength="80" autocomplete="name"></label>' : ""}
          <label>Email<input name="email" type="email" required autocomplete="email"></label>
          <label>Password<input name="password" type="password" required ${signup ? 'minlength="8" maxlength="72"' : ""} autocomplete="${signup ? "new-password" : "current-password"}"></label>
          <p class="error" role="alert"></p>
          <div class="row"><button class="btn">${signup ? "Create account" : "Log in"}</button>
          <button class="link" type="button" id="swap">${signup ? "I have an account" : "Create an account"}</button></div>
        </form>`;
      dialog.querySelector("#swap").onclick = () => { signup = !signup; draw(); };
      dialog.querySelector("#guest").onclick = () => start("/auth/guest", {});
      dialog.querySelector("form").onsubmit = (e) => {
        e.preventDefault();
        start(signup ? "/auth/signup" : "/auth/login", Object.fromEntries(new FormData(e.target)));
      };
    };
    const start = async (path, body) => {
      try {
        user = await api(path, body);
        done = true;
        showAccount();
        dialog.close();
      } catch (e) {
        dialog.querySelector(".error").textContent = e.message;
      }
    };
    dialog.onclose = () => resolve(done);
    draw();
    dialog.showModal();
  });
}

// ---------- movies ----------
async function homePage(current) {
  const movies = await api("/movies");
  if (current !== visit) return;
  const days = [...new Set(movies.flatMap((m) => m.shows.map((s) => dayKey(s.startTime))))].sort();
  let chosen = days[0];
  const draw = () => {
    const rows = movies.map((m) => ({ ...m, shows: m.shows.filter((s) => dayKey(s.startTime) === chosen) })).filter((m) => m.shows.length);
    view.innerHTML = `
      <h1>Pick a seat. Nobody else can take it.</h1>
      <p>Your seats are held for five minutes while you pay. <a href="#/race">Watch 50 users fight over one seat</a> to see how it holds up.</p>
      <div class="days" role="group" aria-label="Choose a day">${days.map((d) => `<button type="button" data-day="${d}" aria-pressed="${d === chosen}">${day(d + "T12:00:00+05:30")}</button>`).join("")}</div>
      ${rows.map((m) => `
        <section class="movie">
          <div><h2>${esc(m.name)}</h2><p class="soft">${m.languages.map(esc).join(", ")}. Rated ${m.rating} out of 10.</p></div>
          <div>${m.shows.map((s) => `
            <div class="venue"><div><strong>${esc(s.theater)}</strong>, ${esc(s.city)}<br><span class="soft">${esc(s.screen)}, from ${rupees(s.fromPrice)}</span></div>
            <a class="time" href="#/show/${s.id}" aria-label="${esc(m.name)} at ${time(s.startTime)}, ${esc(s.theater)}">${time(s.startTime)}</a></div>`).join("")}
          </div>
        </section>`).join("") || '<p style="margin-top:28px">No shows are open right now. New ones are added every night.</p>'}`;
    view.querySelectorAll("[data-day]").forEach((b) => (b.onclick = () => { chosen = b.dataset.day; draw(); view.querySelector(`[data-day="${chosen}"]`).focus(); }));
  };
  draw();
}

// ---------- seat map ----------
async function showPage(current, id) {
  const picked = new Set();
  let busy = false;
  let data = await api("/shows/" + id + "/seats");
  if (current !== visit) return;

  const { show } = data;
  view.innerHTML = `
    <h1>${esc(show.movie)}</h1>
    <p>${esc(show.theater)}, ${esc(show.city)}. ${day(show.startTime)} at ${time(show.startTime)}, ${esc(show.screen)}.</p>
    <div class="booking">
      <div><div class="hall"><div class="screen">Screen this way</div><div id="seats"></div></div>
        <div class="key"><span><i></i>Available</span><span><i class="k2"></i>Your pick</span><span><i class="k3"></i>Held by someone</span><span><i class="k4"></i>Sold</span></div></div>
      <aside class="stub" aria-live="polite" id="stub"></aside>
    </div>`;

  const drawSeats = () => {
    const focused = document.activeElement && document.activeElement.dataset.seat;
    const rows = Object.groupBy ? Object.values(Object.groupBy(data.seats, (s) => s.row)) : Object.values(data.seats.reduce((a, s) => ((a[s.row] = a[s.row] || []).push(s), a), {}));
    let tier = null;
    document.getElementById("seats").innerHTML = rows.map((row) => {
      const heading = row[0].type !== tier ? `<p class="tier">${esc(row[0].type)}, ${rupees(row[0].price)}</p>` : "";
      tier = row[0].type;
      return heading + `<div class="seats"><span aria-hidden="true">${row[0].label[0]}</span>` + row.map((s) => {
        const free = s.status === "available";
        const state = free ? rupees(s.price) : s.status === "blocked" ? "held by someone" : "sold";
        return `<button type="button" class="seat ${s.status === "blocked" ? "held" : ""}" data-seat="${s.id}" aria-pressed="${picked.has(s.id)}" ${free ? "" : "disabled"} aria-label="Seat ${s.label}, ${state}">${s.column + 1}</button>`;
      }).join("") + "</div>";
    }).join("");
    document.querySelectorAll("[data-seat]").forEach((b) => (b.onclick = () => {
      const seat = Number(b.dataset.seat);
      if (picked.has(seat)) picked.delete(seat);
      else if (picked.size >= MAX_SEATS) return toast("You can book up to " + MAX_SEATS + " seats at once.");
      else picked.add(seat);
      b.setAttribute("aria-pressed", picked.has(seat));
      drawStub();
    }));
    if (focused) document.querySelector(`[data-seat="${focused}"]`)?.focus();
  };

  const drawStub = () => {
    const chosen = data.seats.filter((s) => picked.has(s.id));
    document.getElementById("stub").innerHTML = `
      <h2>Your seats</h2>
      ${chosen.length ? `<dl><dt>Seats</dt><dd>${chosen.map((s) => s.label).join(", ")}</dd><dt>Total</dt><dd class="total">${rupees(chosen.reduce((t, s) => t + s.price, 0))}</dd></dl>` : "<p>Choose up to six seats from the map.</p>"}
      <button class="btn gold" id="hold" type="button" ${chosen.length && !busy ? "" : "disabled"}>Hold seats</button>`;
    document.getElementById("hold").onclick = hold;
  };

  const refresh = async () => {
    const fresh = await api("/shows/" + id + "/seats");
    if (current !== visit) return;
    data = fresh;
    const lost = data.seats.filter((s) => picked.has(s.id) && s.status !== "available");
    lost.forEach((s) => picked.delete(s.id));
    if (lost.length && !busy) toast(lost.map((s) => s.label).join(", ") + " was just taken by someone else.");
    drawSeats();
    drawStub();
  };

  const hold = async () => {
    if (!user && !(await askLogin())) return;
    if (current !== visit) return;
    busy = true;
    drawStub();
    try {
      const booking = await api("/bookings", { showId: Number(id), seatIds: [...picked] });
      location.hash = "#/pay/" + booking.id;
    } catch (e) {
      if (e.status === 401) { user = null; showAccount(); toast("Your session ended. Log in and try again."); }
      else toast(e.message);
      await refresh().catch(() => {});
      busy = false;
      if (current === visit) drawStub();
    }
  };

  drawSeats();
  drawStub();
  timers.push(setInterval(() => { if (!busy && !document.hidden) refresh().catch(() => {}); }, 4000));
}

// ---------- payment ----------
async function payPage(current, id) {
  if (!user && !(await askLogin())) return void (location.hash = "#/");
  const booking = (await api("/bookings")).find((b) => b.id === Number(id));
  if (current !== visit) return;
  if (!booking) throw new Error("That booking was not found in your account.");
  if (booking.status === "Confirmed") return ticket(booking);
  if (booking.status !== "Pending") return ended();

  view.innerHTML = `
    <h1>Pay to keep your seats</h1>
    <p>Seats ${esc(booking.seats)} are held for you for <span class="clock" id="clock"></span>. After that they go back on sale.</p>
    <div class="booking"><form>
        <label>Pay with<select name="mode"><option value="UPI">UPI</option><option value="creditCard">Credit card</option><option value="DebitCard">Debit card</option><option value="Wallet">Wallet</option></select></label>
        <label class="check"><input type="checkbox" name="fail">Simulate a declined payment</label>
        <p class="error" role="alert"></p>
        <div class="row"><button class="btn gold">Pay ${rupees(booking.amount)}</button><button class="btn plain" type="button" id="cancel">Release seats</button></div>
      </form>${stub(booking)}</div>`;

  const deadline = Date.now() + booking.secondsLeft * 1000;
  const tick = () => {
    const left = Math.max(0, Math.round((deadline - Date.now()) / 1000));
    document.getElementById("clock").textContent = clock(left);
    if (!left) { stopTimers(); ended(); }
  };
  tick();
  timers.push(setInterval(tick, 1000));

  const form = view.querySelector("form");
  const act = async (path, body) => {
    form.querySelectorAll("button").forEach((b) => (b.disabled = true));
    try { return await api(path, body); }
    catch (e) { if (form.isConnected) form.querySelector(".error").textContent = e.message; return null; }
    finally { form.querySelectorAll("button").forEach((b) => (b.disabled = false)); }
  };
  form.onsubmit = async (e) => {
    e.preventDefault();
    const result = await act(`/bookings/${id}/pay`, { mode: form.mode.value, simulateFailure: form.fail.checked });
    if (!result || current !== visit) return;
    if (result.status === "Confirmed") { stopTimers(); ticket(result); }
    else form.querySelector(".error").textContent = "The payment was declined. Your seats are still held, so you can try again.";
  };
  document.getElementById("cancel").onclick = async () => {
    if ((await act(`/bookings/${id}/cancel`, {})) && current === visit) { toast("Seats released"); location.hash = "#/"; }
  };
}

const stub = (b) => `<aside class="stub"><h2>${esc(b.movie)}</h2><dl><dt>Where</dt><dd>${esc(b.theater)}, ${esc(b.screen)}</dd><dt>When</dt><dd>${day(b.startTime)}, ${time(b.startTime)}</dd><dt>Seats</dt><dd>${esc(b.seats)}</dd>${b.paymentRef ? `<dt>Payment reference</dt><dd>${esc(b.paymentRef)}</dd>` : ""}<dt>Total</dt><dd class="total">${rupees(b.amount)}</dd></dl></aside>`;

function ticket(b) {
  view.innerHTML = `<h1>You're booked</h1><p>Seats ${esc(b.seats)} are yours. This is a demo, so there is no real ticket.</p><div style="max-width:380px;margin:28px 0">${stub(b)}</div><div class="row"><a class="btn" href="#/bookings">See my bookings</a></div>`;
  view.focus();
}

function ended() {
  view.innerHTML = `<h1>This hold has ended</h1><p>The seats are going back on sale. They may still be free if you choose again.</p><a class="btn" href="#/">See movies</a>`;
  view.focus();
}

// ---------- bookings ----------
async function bookingsPage(current) {
  if (!user) {
    view.innerHTML = `<h1>My bookings</h1><p>Log in or continue as a guest to see your bookings.</p><button class="btn" type="button">Log in</button>`;
    view.querySelector("button").onclick = async () => (await askLogin()) && route();
    return;
  }
  const list = await api("/bookings");
  if (current !== visit) return;
  const label = { Pending: "Waiting for payment", Confirmed: "Booked", Expired: "Hold expired", Cancelled: "Released" };
  view.innerHTML = `<h1>My bookings</h1>` + (list.map((b) => `
    <article class="history"><div><h2>${esc(b.movie)}</h2><p>${day(b.startTime)}, ${time(b.startTime)} at ${esc(b.theater)}. Seats ${esc(b.seats)}.</p></div>
    <div class="row"><strong>${rupees(b.amount)}</strong><span class="state ${b.status}">${label[b.status]}</span>${b.status === "Pending" ? `<a class="btn gold" href="#/pay/${b.id}">Pay now</a>` : ""}</div></article>`).join("")
    || `<p>You have no bookings yet.</p><a class="btn" href="#/">See movies</a>`);
}

// ---------- race ----------
function racePage(current) {
  const lane = (id, title, text, button) => `
    <section class="lane" id="${id}"><h2>${title}</h2><p>${text}</p>
      <div class="crowd" aria-hidden="true">${"<i></i>".repeat(50)}</div>
      <p class="verdict" role="status">Each dot is a user. They all want the same seat.</p>
      <button class="btn" type="button">${button}</button></section>`;
  view.innerHTML = `
    <h1>50 users, one seat</h1>
    <p>Each button sends 50 booking attempts to the server at the same moment, against the real MySQL database. The right number of winners is one.</p>
    <div class="arena">
      ${lane("unlocked", "Without a lock", "The first version checked the seat, then saved it. Two users can both see it as free.", "Run without a lock")}
      ${lane("locked", "With a row lock", "The booking code this site uses. The first user locks the seat's row and everyone else waits their turn.", "Run with a row lock")}
    </div>
    <h2>What makes the difference</h2>
    <p>The status is read and changed inside one transaction, while the database holds the row. A user who was waiting then reads the new status and is turned away.</p>
    <pre><code>@Lock(LockModeType.PESSIMISTIC_WRITE)   // SELECT ... FOR UPDATE
@Query("select s from SeatShow s where s.show.id = :showId and s.id in :ids order by s.id")
List&lt;SeatShow&gt; lockSeats(int showId, Collection&lt;Integer&gt; ids);</code></pre>`;

  const buttons = view.querySelectorAll(".lane button");
  const run = async (id) => {
    const el = document.getElementById(id);
    const verdict = el.querySelector(".verdict");
    const dots = [...el.querySelectorAll(".crowd i")];
    buttons.forEach((b) => (b.disabled = true));
    dots.forEach((d) => (d.className = ""));
    verdict.className = "verdict";
    verdict.textContent = "Racing...";
    try {
      const r = await api("/demo/race?locked=" + (id === "locked"), {});
      if (current !== visit) return;
      const good = r.succeeded === 1;
      // The server returns totals, so which dots light up is only illustrative.
      const order = dots.map((d) => [Math.random(), d]).sort((a, b) => a[0] - b[0]).map((x) => x[1]);
      order.forEach((d, i) => (d.className = i < r.succeeded ? (good ? "ok" : "bad") : "lost"));
      verdict.classList.add(good ? "ok" : "bad");
      verdict.textContent = (good ? "1 user got the seat and " + r.rejected + " were turned away" : r.succeeded + " users were all told they got the same seat")
        + ", in " + r.durationMs + " ms." + (r.errors ? " " + r.errors + " attempts failed." : "")
        + (good && id === "unlocked" ? " Lucky this time. Run it again." : "");
    } catch (e) {
      if (current === visit) verdict.textContent = e.message;
    } finally {
      buttons.forEach((b) => (b.disabled = false));
    }
  };
  buttons.forEach((b) => (b.onclick = () => run(b.closest(".lane").id)));
}

// ---------- routing ----------
function stopTimers() {
  timers.forEach(clearInterval);
  timers = [];
}

async function route() {
  stopTimers();
  const current = ++visit;
  const [page = "", id] = location.hash.replace(/^#\/?/, "").split("/");
  const pages = { "": homePage, show: showPage, pay: payPage, bookings: bookingsPage, race: racePage };
  const active = { "": "home", show: "home", pay: "bookings" }[page] || page;
  document.querySelectorAll("[data-nav]").forEach((a) => (a.dataset.nav === active ? a.setAttribute("aria-current", "page") : a.removeAttribute("aria-current")));
  view.innerHTML = '<p class="soft">Loading...</p>';
  window.scrollTo(0, 0);
  try {
    await (pages[page] || homePage)(current, id);
  } catch (e) {
    if (current !== visit) return;
    view.innerHTML = `<h1>That didn't load</h1><p>${esc(e.message)}</p><a class="btn" href="#/">See movies</a>`;
  }
}

window.addEventListener("hashchange", route);
loadUser().then(route);
