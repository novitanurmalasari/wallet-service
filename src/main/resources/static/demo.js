// Live demo of the wallet API. Plain JavaScript, no build step: every action is a real call to /api/v1.
'use strict';

const API = 'api/v1';
const STORE = 'wallet-demo-accounts';
const $ = (selector) => document.querySelector(selector);

const state = { ids: JSON.parse(localStorage.getItem(STORE) || 'null'), accounts: {}, tab: 'alice' };

const rupiah = new Intl.NumberFormat('id-ID', { style: 'currency', currency: 'IDR', minimumFractionDigits: 0, maximumFractionDigits: 2 });
const money = (value) => rupiah.format(Number(value));
const cents = (value) => Math.round(Number(value) * 100);
const newKey = () => crypto.randomUUID ? crypto.randomUUID()
  : 'key-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 10);

// One request, logged. Returns { status, body, replayed } and never throws on HTTP errors.
async function call(method, path, body, idempotencyKey, { log = true } = {}) {
  const headers = { 'Content-Type': 'application/json' };
  if (idempotencyKey) headers['Idempotency-Key'] = idempotencyKey;
  let status = 0, json = null, replayed = null;
  try {
    const response = await fetch(`${API}${path}`, { method, headers, body: body ? JSON.stringify(body) : undefined });
    status = response.status;
    replayed = response.headers.get('Idempotent-Replayed');
    const text = await response.text();
    json = text ? JSON.parse(text) : null;
  } catch (error) {
    json = { detail: 'The API did not answer: ' + error.message };
  }
  if (log) addLog(method, path, idempotencyKey, status, replayed, json);
  return { status, body: json, replayed: replayed === 'true' };
}

function addLog(method, path, key, status, replayed, body) {
  const item = document.createElement('li');
  const badge = el('span', `status s${String(status)[0]}`, status || 'ERR');
  const request = el('span', 'req', `${method} ${shortPath(path)}${key ? `  key=${short(key)}` : ''}`);
  const why = el('span', 'why', names(explain(status, body)));
  if (replayed === 'true') why.prepend(el('span', 'replayed', 'replayed'), ' ');
  item.append(badge, request, why);
  $('#log').prepend(item);
}

function explain(status, body) {
  if (status >= 400 || status === 0) return [body?.code, body?.detail].filter(Boolean).join(': ') || 'Failed';
  if (body?.type && body?.amount !== undefined) return `${body.type} ${money(body.amount)}`;
  if (body?.ownerName) return `${body.ownerName}: ${money(body.balance)} (${body.status})`;
  return 'OK';
}

function shortPath(path) {
  return path.replace(UUID, (id) => id === state.ids?.alice ? '{alice}' : id === state.ids?.bob ? '{bob}' : '{id}');
}
// Error details name accounts by id; show who they are instead.
function names(text) {
  return text.replace(UUID, (id) => id === state.ids?.alice ? 'Alice' : id === state.ids?.bob ? 'Bob' : id)
    .replace(/Account (Alice|Bob)/g, '$1');
}
const UUID = /[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/g;
const short = (key) => key.length > 14 ? key.slice(0, 8) + '…' : key;

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined) node.textContent = text;
  return node;
}

// ---------- accounts ----------

async function openWallets() {
  const alice = await call('POST', '/accounts', { ownerName: 'Alice', currency: 'IDR' });
  const bob = await call('POST', '/accounts', { ownerName: 'Bob', currency: 'IDR' });
  if (alice.status !== 201 || bob.status !== 201) return;
  state.ids = { alice: alice.body.id, bob: bob.body.id };
  localStorage.setItem(STORE, JSON.stringify(state.ids));
  await call('POST', `/accounts/${state.ids.alice}/top-ups`, { amount: 500000, description: 'Salary' }, newKey());
  show();
}

async function refresh(flash = []) {
  for (const who of ['alice', 'bob']) {
    const result = await call('GET', `/accounts/${state.ids[who]}`, null, null, { log: false });
    if (result.status === 404) return forget();
    state.accounts[who] = result.body;
    renderAccount(who, flash.includes(who));
  }
  await renderStatement();
}

function renderAccount(who, flash) {
  const account = state.accounts[who];
  const card = document.querySelector(`.account[data-who="${who}"]`);
  const frozen = account.status === 'FROZEN';
  card.replaceChildren(
    wrap('who', el('span', 'avatar', account.ownerName[0]), el('span', null, account.ownerName)),
    el('div', 'balance money', money(account.balance)),
    wrap('meta',
      wrap(null, el('span', `pill ${account.status}`, account.status === 'ACTIVE' ? 'Active' : 'Frozen'),
        ' ', el('span', null, account.currency)),
      button(frozen ? 'Unfreeze' : 'Freeze', 'ghost', () => setStatus(who, frozen ? 'ACTIVE' : 'FROZEN'))));
  if (flash) {
    card.classList.add('flash');
    setTimeout(() => card.classList.remove('flash'), 700);
  }
}

function wrap(className, ...children) {
  const node = el('div', className);
  node.append(...children);
  return node;
}

function button(label, className, onClick) {
  const node = el('button', className, label);
  node.type = 'button';
  node.addEventListener('click', onClick);
  return node;
}

async function setStatus(who, status) {
  await call('PATCH', `/accounts/${state.ids[who]}/status`, { status });
  await refresh([who]);
}

// ---------- statement & ledger check ----------

async function renderStatement() {
  const who = state.tab;
  const result = await call('GET', `/accounts/${state.ids[who]}/statement?size=100`, null, null, { log: false });
  const rows = result.body?.content ?? [];
  const body = $('#statement');
  body.replaceChildren();
  if (!rows.length) {
    const cell = el('td', 'empty', 'No ledger entries yet.');
    cell.colSpan = 5;
    body.append(wrapRow(cell));
  }
  for (const entry of rows) {
    const plus = Number(entry.amount) > 0;
    body.append(wrapRow(
      el('td', null, new Date(entry.createdAt).toLocaleTimeString()),
      el('td', null, entry.type.replace('_', ' ')),
      el('td', `r ${plus ? 'plus' : 'minus'}`, (plus ? '+' : '−') + money(Math.abs(Number(entry.amount)))),
      el('td', 'r', money(entry.balanceAfter)),
      el('td', null, entry.description ?? '')));
  }
  const check = $('#ledgerCheck');
  const total = rows.reduce((sum, entry) => sum + cents(entry.amount), 0);
  const balance = cents(state.accounts[who].balance);
  if (result.body?.totalElements > rows.length) {
    check.className = 'check';
    check.textContent = `Showing the newest ${rows.length} of ${result.body.totalElements} entries.`;
  } else if (total === balance) {
    check.className = 'check ok';
    check.textContent = `✓ Ledger adds up: ${rows.length} entries sum to ${money(total / 100)}, exactly the balance.`;
  } else {
    check.className = 'check bad';
    check.textContent = `✗ Ledger sums to ${money(total / 100)} but the balance is ${money(balance / 100)}.`;
  }
}

function wrapRow(...cells) {
  const row = el('tr');
  row.append(...cells);
  return row;
}

// ---------- scenarios ----------

function transferBody(amount, extra = {}) {
  return { sourceAccountId: state.ids.alice, targetAccountId: state.ids.bob, amount, ...extra };
}

async function send(times) {
  const amount = Number($('#amount').value);
  const key = $('#key').value.trim();
  for (let i = 0; i < times; i++) {
    await call('POST', '/transfers', transferBody(amount, { description: 'Dinner' }), key);
  }
  await refresh(['alice', 'bob']);
}

async function rush() {
  const before = cents(state.accounts.alice.balance);
  const results = await Promise.all(Array.from({ length: 20 }, (_, i) =>
    call('POST', '/transfers', transferBody(50000, { description: `Rush #${i + 1}` }), newKey())));
  const ok = results.filter((r) => r.status === 201).length;
  const refused = results.filter((r) => r.body?.code === 'INSUFFICIENT_FUNDS').length;
  const other = results.length - ok - refused;
  await refresh(['alice', 'bob']);
  const after = cents(state.accounts.alice.balance);
  const output = $('#rushResult');
  output.hidden = false;
  output.textContent = `${ok} went through, ${refused} were refused with INSUFFICIENT_FUNDS`
    + (other ? `, ${other} failed for another reason (see the log)` : '')
    + `. Alice went from ${money(before / 100)} to ${money(after / 100)}, never below zero. `
    + (ok ? '' : 'Top Alice up or start over to try again.');
}

const attempts = {
  overdraw: () => call('POST', `/accounts/${state.ids.bob}/withdrawals`,
    { amount: Number(state.accounts.bob.balance) + 1000000, description: 'Too much' }, newKey()),
  reuse: async () => {
    const key = newKey();
    await call('POST', '/transfers', transferBody(1, { description: 'First use of the key' }), key);
    return call('POST', '/transfers', transferBody(2, { description: 'Same key, other amount' }), key);
  },
  self: () => call('POST', '/transfers', { sourceAccountId: state.ids.alice, targetAccountId: state.ids.alice, amount: 1 }, newKey()),
  nokey: () => call('POST', '/transfers', transferBody(1)),
};

// ---------- wiring ----------

function busy(fn) {
  return async (event) => {
    const buttons = document.querySelectorAll('button');
    buttons.forEach((b) => (b.disabled = true));
    try { await fn(event); } finally { buttons.forEach((b) => (b.disabled = false)); }
  };
}

function forget() {
  localStorage.removeItem(STORE);
  state.ids = null;
  show();
}

function show() {
  $('#empty').hidden = !!state.ids;
  $('#demo').hidden = !state.ids;
  if (state.ids) refresh();
}

$('#start').addEventListener('click', busy(openWallets));
$('#reset').addEventListener('click', busy(async () => { $('#log').replaceChildren(); $('#rushResult').hidden = true; await openWallets(); }));
$('#newKey').addEventListener('click', () => ($('#key').value = newKey()));
$('#send').addEventListener('click', busy(() => send(1)));
$('#sendTwice').addEventListener('click', busy(() => send(2)));
$('#rush').addEventListener('click', busy(rush));
$('#clearLog').addEventListener('click', () => $('#log').replaceChildren());
document.querySelectorAll('[data-break]').forEach((b) =>
  b.addEventListener('click', busy(async () => { await attempts[b.dataset.break](); await refresh(['alice', 'bob']); })));
document.querySelectorAll('[data-tab]').forEach((tab) => tab.addEventListener('click', busy(async () => {
  state.tab = tab.dataset.tab;
  document.querySelectorAll('[data-tab]').forEach((t) => t.setAttribute('aria-selected', String(t === tab)));
  await renderStatement();
})));

$('#key').value = newKey();
show();
