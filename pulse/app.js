// GS Compta PulseLock — interface Nova Pulse (prototype HTML Android, hors ligne, local uniquement)
import * as C from './core.js';
import * as V from './vault.js';
import { demoState } from './demo.js';

// ---------- état ----------
let S = null;
const ui = { tab: 'home', view: null, statsView: 'week', anchor: null, compare: true, pick: null, jf: 'all', q: '', sq: '', scat: '', jlimit: 21, addMode: 'sale', draft: null };
const sheets = [];
const today = () => { const d = new Date(); return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`; };
ui.anchor = today();

let _A = null, _AS = null, _SV = null, _SVS = null;
const an = () => (_AS === S ? _A : (_AS = S, _A = C.analyze(S)));
const sv = () => (_SVS === S ? _SV : (_SVS = S, _SV = C.stockView(S, an().L)));
const eur = c => C.fmtEUR(c);
const P = id => S.products.find(p => p.id === id);
const CL = id => S.clients.find(c => c.id === id);
const clientName = id => (id ? CL(id)?.name || 'Client supprimé' : 'Vente anonyme');
const liveClients = () => S.clients.filter(c => !c.mergedInto).sort((a, b) => a.name.localeCompare(b.name, 'fr'));
const supName = id => S.suppliers.find(f => f.id === id)?.name || '—';

// ---------- DOM ----------
function h(tag, props, ...kids) {
  const el = document.createElement(tag);
  for (const [k, v] of Object.entries(props || {})) {
    if (v == null || v === false) continue;
    if (k.startsWith('on')) el.addEventListener(k.slice(2), v);
    else if (k === 'class') el.className = v;
    else if (k === 'style') el.style.cssText = v;
    else if (k === 'value' || k === 'checked') el[k] = v;
    else el.setAttribute(k, v === true ? '' : v);
  }
  add(el, kids); return el;
}
function add(el, kids) { for (const k of kids.flat(Infinity)) { if (k == null || k === false) continue; el.append(k instanceof Node ? k : document.createTextNode(String(k))); } }
const NS = 'http://www.w3.org/2000/svg';
function s(tag, attrs, ...kids) { const el = document.createElementNS(NS, tag); for (const [k, v] of Object.entries(attrs || {})) if (v != null) { if (k.startsWith('on')) el.addEventListener(k.slice(2), v); else el.setAttribute(k, v); } add(el, kids); return el; }
const PATHS = {
  home: 'M3 11l9-7 9 7v9a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z', journal: 'M5 4h14v16H5zM8 8h8M8 12h8M8 16h5', plus: 'M12 5v14M5 12h14',
  box: 'M3 7l9-4 9 4-9 4-9-4zm0 0v10l9 4 9-4V7M12 11v10', chart: 'M4 20V10M10 20V4M16 20v-7M22 20H2', menu: 'M4 7h16M4 12h16M4 17h16',
  gear: 'M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6zm7.4-3a7.4 7.4 0 0 0-.1-1.3l2-1.6-2-3.4-2.4 1a7.6 7.6 0 0 0-2.2-1.3L14.3 2h-4l-.4 2.5a7.6 7.6 0 0 0-2.2 1.3l-2.4-1-2 3.4 2 1.6a7.4 7.4 0 0 0 0 2.6l-2 1.6 2 3.4 2.4-1a7.6 7.6 0 0 0 2.2 1.3l.4 2.6h4l.4-2.6a7.6 7.6 0 0 0 2.2-1.3l2.4 1 2-3.4-2-1.6c.1-.4.1-.9.1-1.3z',
  lock: 'M6 11h12v10H6zM8 11V7a4 4 0 0 1 8 0v4', users: 'M16 20v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2M9 10a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM22 20v-2a4 4 0 0 0-3-3.9M16 2.1a4 4 0 0 1 0 7.8',
  truck: 'M1 4h14v12H1zM15 9h4l3 3v4h-7M5.5 19a2 2 0 1 0 0-4 2 2 0 0 0 0 4zM18.5 19a2 2 0 1 0 0-4 2 2 0 0 0 0 4z', wallet: 'M3 6h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H3zM3 6l13-3v3M16 13h2',
  receipt: 'M5 2h14v20l-3-2-2 2-2-2-2 2-2-2-3 2zM9 7h6M9 11h6M9 15h4', trash: 'M3 6h18M8 6V4h8v2M6 6l1 15h10l1-15', shield: 'M12 2l8 4v6c0 5-3.5 9-8 10-4.5-1-8-5-8-10V6z',
  check: 'M4 12l5 5L20 6', clock: 'M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20zM12 6v6l4 2', bag: 'M5 8h14l-1 13H6zM9 8V6a3 3 0 0 1 6 0v2', chev: 'M9 6l6 6-6 6',
  left: 'M15 6l-6 6 6 6', x: 'M6 6l12 12M18 6L6 18', cash: 'M2 6h20v12H2zM12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM6 9v.01M18 15v.01', info: 'M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20zM12 16v-5M12 8v.01',
  download: 'M12 3v12M7 10l5 5 5-5M4 21h16', arrows: 'M7 4v16M3 8l4-4 4 4M17 20V4M13 16l4 4 4-4', back: 'M3 12h18M3 12l6-6M3 12l6 6'
};
const icon = (n, cls) => s('svg', { viewBox: '0 0 24 24', fill: 'none', stroke: 'currentColor', 'stroke-width': 1.8, 'stroke-linecap': 'round', 'stroke-linejoin': 'round', class: cls }, s('path', { d: PATHS[n] }));

function toast(msg, kind = '') {
  document.querySelectorAll('.toast').forEach(t => t.remove());
  const t = h('div', { class: 'toast ' + kind, role: 'status' }, msg); document.body.append(t);
  setTimeout(() => t.remove(), kind === 'bad' ? 4800 : 2600);
}

// ---------- exécution de commandes ----------
function exec(name, args, okMsg) {
  try {
    const r = C.run(S, name, args); S = r.state; V.save(S).catch(e => toast('Échec de l’enregistrement local : ' + e.message, 'bad'));
    render(); if (okMsg) toast(okMsg, 'ok'); return { ok: true, result: r.result };
  } catch (e) { toast(e.business ? e.message : 'Erreur : ' + e.message, 'bad'); if (!e.business) console.error(e); return { ok: false }; }
}

// ---------- feuilles ----------
function sheet(title, build, opts = {}) {
  const sh = { title, build, opts };
  sh.wrap = h('div', { class: 'sheet-wrap', onclick: e => { if (e.target === sh.wrap) closeSheet(sh); } });
  sh.panel = h('div', { class: 'sheet', role: 'dialog', 'aria-modal': 'true', 'aria-label': title });
  sh.wrap.append(sh.panel); document.body.append(sh.wrap); sheets.push(sh); drawSheet(sh); return sh;
}
function drawSheet(sh) {
  const body = sh.build(sh); if (body === null) return closeSheet(sh);
  sh.panel.replaceChildren(h('div', { class: 'grab' }), h('header', {}, h('h3', {}, typeof sh.title === 'function' ? sh.title() : sh.title), h('button', { class: 'iconbtn', 'aria-label': 'Fermer', onclick: () => closeSheet(sh) }, icon('x'))), body);
}
function closeSheet(sh) { const i = sheets.indexOf(sh); if (i >= 0) sheets.splice(i, 1); sh.wrap.remove(); }
function closeAllSheets() { [...sheets].forEach(closeSheet); }
function ask({ title, text, ok = 'Confirmer', danger = false, input = null }) {
  return new Promise(res => {
    let val = input?.value || '';
    const sh = sheet(title, () => h('div', {},
      text && h('p', { class: 'muted', style: 'margin-top:0' }, text),
      input && h('label', { class: 'field' }, h('span', {}, input.label), h('input', { class: 'input', type: input.type || 'text', inputmode: input.inputmode, placeholder: input.placeholder || '', value: val, oninput: e => (val = e.target.value) })),
      h('div', { class: 'btns' }, h('button', { class: 'btn', onclick: () => { closeSheet(sh); res(false); } }, 'Annuler'),
        h('button', { class: 'btn ' + (danger ? 'danger' : 'primary'), onclick: () => { closeSheet(sh); res(input ? val : true); } }, ok))));
    sh.wrap.addEventListener('click', e => { if (e.target === sh.wrap) res(false); });
  });
}

// ---------- composants ----------
const kpi = (l, v, d, opts = {}) => h(opts.onclick ? 'button' : 'div', { class: 'kpi' + (opts.big ? ' big' : '') + (opts.onclick ? ' tap' : ''), onclick: opts.onclick },
  h('div', { class: 'l' }, opts.dot && h('i', { class: 'dot', style: `background:${opts.dot}` }), l), h('div', { class: 'v ' + (opts.cls || '') }, v), d != null && h('div', { class: 'd' }, d));
const kv = (k, v, cls = '') => h('div', { class: 'kv ' + cls }, h('span', {}, k), h('b', {}, v));
const PAYLBL = { paid: 'Réglée', partial: 'Partielle', unpaid: 'Impayée' };
const payBadge = st => h('span', { class: 'badge ' + st }, PAYLBL[st]);
function delta(cur, prev, invert = false) {
  if (prev == null || !ui.compare) return null;
  if (prev === 0 && cur === 0) return h('span', { class: 'delta flat' }, '= période préc.');
  if (prev === 0) return h('span', { class: 'delta flat' }, 'préc. : 0');
  const r = (cur - prev) / Math.abs(prev); const up = r > 0.0005, down = r < -0.0005;
  const txt = Math.abs(r) >= 10 ? '×' + (cur / prev).toLocaleString('fr-FR', { maximumFractionDigits: 0 }) : C.fmtPct(Math.abs(r));
  return h('span', { class: 'delta ' + (up !== invert && (up || down) ? 'up' : up || down ? 'down' : 'flat') }, (up ? '▲ ' : down ? '▼ ' : '= ') + txt);
}
function qtySummary(o) { return o.lines.length === 1 ? C.fmtQty(o.lines[0].qty, P(o.lines[0].productId)?.unit) : `${o.lines.length} articles`; }
function orderRow(o) {
  const st = C.orderPayState(S, o), pend = o.status === 'pending';
  return h('button', { class: 'row', onclick: () => openOrder(o.id) },
    h('span', { class: 'ico ' + (pend ? 'pending' : st) }, icon(pend ? 'clock' : 'bag')),
    h('span', { class: 'mid' }, h('b', {}, clientName(o.clientId)), h('small', {}, o.address || 'Adresse non renseignée'), h('small', { class: 'faint' }, o.lines.map(l => P(l.productId)?.name).join(', '))),
    h('span', { class: 'right' }, h('small', {}, qtySummary(o)), h('b', { class: 'amt' }, eur(C.orderBilled(S, o))), pend ? h('span', { class: 'badge pending' }, 'En attente') : payBadge(st)));
}

// ---------- rendu ----------
const root = document.getElementById('view');
function render() {
  document.querySelectorAll('.tab').forEach(t => t.classList.toggle('on', !ui.view && t.dataset.tab === ui.tab));
  document.querySelectorAll('.drawer .item').forEach(t => t.classList.toggle('on', t.dataset.view === ui.view));
  const fn = ui.view ? VIEWS[ui.view] : TABS[ui.tab];
  root.replaceChildren(fn());
  sheets.forEach(drawSheet);
}
function go(tab) { ui.tab = tab; ui.view = null; ui.pick = null; closeDrawer(); render(); window.scrollTo({ top: 0 }); }
function goView(v) { ui.view = v; closeDrawer(); render(); window.scrollTo({ top: 0 }); }

// ===== ACCUEIL =====
function homeTab() {
  const t = today(), A = an(), b = C.balancesAt(S, t, A.M), R = C.receivables(S), F = C.payables(S);
  const stockValue = sv().reduce((x, v) => x + v.value, 0), d = C.dayDetail(A, t);
  const low = sv().filter(v => v.low);
  const todays = S.orders.filter(o => !o.deleted && (o.date === t || o.deliveredDate === t)).sort((a, b) => b.seq - a.seq);
  const pays = S.payments.filter(p => p.date === t).sort((a, b) => b.seq - a.seq);
  return h('div', {},
    h('h1', {}, 'Bonjour'), h('p', { class: 'sub', style: 'text-transform:capitalize' }, C.fmtDate(t, { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' })),
    !V.hasPin() && h('div', { class: 'banner' }, icon('shield'), h('span', {}, 'Données non chiffrées. ', h('button', { style: 'text-decoration:underline', onclick: setupPin }, 'Créer un code PulseLock'))),
    h('div', { class: 'orbit' },
      h('div', { class: 'sphere main' }, h('div', { class: 'l' }, 'Espèces disponibles'), h('div', { class: 'v num' }, eur(b.cash)), h('div', { class: 'd' }, `Aujourd’hui : +${eur(d.cashIn)} / −${eur(d.cashOut)}`)),
      h('button', { class: 'sphere sat s1', onclick: () => goView('clients') }, h('div', { class: 'l' }, 'Créances', h('br'), 'clients'), h('div', { class: 'v num' }, eur(R.net, { short: true }))),
      h('button', { class: 'sphere sat s2', onclick: () => goView('suppliers') }, h('div', { class: 'l' }, 'Dettes', h('br'), 'fournisseurs'), h('div', { class: 'v num' }, eur(F.debt, { short: true }))),
      h('button', { class: 'sphere sat s3', onclick: () => go('stocks') }, h('div', { class: 'l' }, 'Stock', h('br'), 'au coût'), h('div', { class: 'v num' }, eur(stockValue, { short: true })))),
    C.showTotalTreasury(b) && h('div', { class: 'banner info' }, icon('wallet'), h('span', {}, 'Trésorerie totale ', h('b', {}, eur(b.total)), ` (espèces ${eur(b.cash)} + comptes ${eur(b.bank)}).`)),
    h('div', { class: 'grid2', style: 'margin-top:12px' },
      kpi('CA du jour', eur(d.revenue), `${d.stats.orders} vente(s) livrée(s)`, { onclick: () => { ui.statsView = 'day'; ui.anchor = t; go('stats'); } }),
      kpi('Bénéfice du jour', eur(d.profit), 'après coût d’achat et dépenses', { cls: d.profit < 0 ? 'bad' : '', onclick: () => { ui.statsView = 'day'; ui.anchor = t; go('stats'); } }),
      kpi('En attente', String(R.pendingCount), `${eur(R.pendingAmount)} à livrer`, { onclick: () => { ui.jf = 'pending'; go('journal'); } }),
      kpi('Alertes stock', String(low.length), low.length ? low.map(v => v.product.name).slice(0, 2).join(', ') : 'Aucune rupture prévue', { cls: low.length ? 'warn' : '', onclick: () => go('stocks') })),
    h('h2', {}, 'Journal du jour', h('button', { class: 'more', onclick: () => go('journal') }, 'Tout voir')),
    h('div', { class: 'card' }, todays.length || pays.length ? [
      todays.map(orderRow),
      pays.filter(p => !todays.some(o => S.allocations.some(a => a.paymentId === p.id && a.orderId === o.id))).map(paymentRow)
    ] : h('div', { class: 'empty' }, 'Aucune opération aujourd’hui.', h('br'), h('button', { class: 'btn sm primary', style: 'margin-top:10px', onclick: () => go('add') }, icon('plus'), 'Ajouter une commande'))));
}
function paymentRow(p) {
  const refund = p.kind === 'refund';
  return h('button', { class: 'row' + (p.cancelled ? ' struck' : ''), onclick: () => p.clientId && openClient(p.clientId) },
    h('span', { class: 'ico ' + (p.cancelled ? '' : 'paid') }, icon('cash')),
    h('span', { class: 'mid' }, h('b', {}, (refund ? 'Remboursement — ' : 'Encaissement — ') + clientName(p.clientId)), h('small', {}, C.METHODS[p.method] + (p.cancelled ? ` · annulé : ${p.cancelReason}` : C.paymentFree(S, p) > 0 && !refund ? ` · acompte non affecté ${eur(C.paymentFree(S, p))}` : ''))),
    h('span', { class: 'right' }, h('b', { class: 'amt ' + (refund ? 'bad' : 'ok') }, (refund ? '−' : '+') + eur(p.amount))));
}

// ===== JOURNAL =====
function journalTab() {
  const q = C.normName(ui.q);
  const F = { all: () => true, pending: o => o.status === 'pending', delivered: o => o.status === 'delivered', due: o => C.orderDue(S, o) > 0 };
  const list = S.orders.filter(o => !o.deleted && F[ui.jf](o) && (!q || C.normName(clientName(o.clientId) + ' ' + o.address + ' ' + o.lines.map(l => P(l.productId)?.name).join(' ')).includes(q)));
  const days = new Map(); for (const o of list) { if (!days.has(o.date)) days.set(o.date, []); days.get(o.date).push(o); }
  const keys = [...days.keys()].sort().reverse(), shown = keys.slice(0, ui.jlimit);
  return h('div', {},
    h('h1', {}, 'Journal'), h('p', { class: 'sub' }, `${list.length} commande(s) · touchez un jour pour le déplier`),
    h('input', { class: 'input', type: 'search', placeholder: 'Rechercher client, adresse, produit…', value: ui.q, oninput: e => { ui.q = e.target.value; const pos = e.target.selectionStart; render(); const i = root.querySelector('input[type=search]'); i.focus(); i.setSelectionRange(pos, pos); } }),
    h('div', { class: 'chips', style: 'margin:10px 0 12px' }, [['all', 'Toutes'], ['pending', 'En attente'], ['delivered', 'Livrées'], ['due', 'À encaisser']].map(([k, l]) => h('button', { class: 'chip' + (ui.jf === k ? ' on' : ''), onclick: () => { ui.jf = k; render(); } }, l))),
    shown.length ? shown.map((d, i) => {
      const os = days.get(d).sort((a, b) => b.seq - a.seq);
      const tot = os.reduce((t, o) => t + C.orderBilled(S, o), 0);
      const qtys = {}; os.forEach(o => o.lines.forEach(l => { const u = P(l.productId)?.unit; qtys[u] = (qtys[u] || 0) + l.qty; }));
      return h('details', { class: 'day', open: i < 2 || !!q },
        h('summary', {}, h('span', { class: 'when' }, h('b', {}, C.fmtDate(d, { weekday: 'long', day: 'numeric', month: 'long' })), h('small', {}, `${os.length} commande(s) · ${Object.entries(qtys).map(([u, x]) => C.fmtQty(x, u)).join(' · ')}`)),
          h('span', { class: 'tot' }, h('b', { class: 'amt' }, eur(tot)), h('small', {}, `${os.filter(o => o.status === 'pending').length} en attente`)), icon('chev', 'chev')),
        h('div', { class: 'rows' }, os.map(orderRow)));
    }) : h('div', { class: 'card empty' }, 'Aucune commande pour ce filtre.'),
    keys.length > shown.length && h('button', { class: 'btn block', onclick: () => { ui.jlimit += 21; render(); } }, 'Afficher les jours précédents'));
}

// ===== FICHE COMMANDE =====
function openOrder(id) {
  sheet(() => 'Commande ' + clientName(S.orders.find(o => o.id === id)?.clientId), () => {
    const o = S.orders.find(x => x.id === id); if (!o || o.deleted) return null;
    const billed = C.orderBilled(S, o), paid = C.orderPaid(S, o), due = billed - paid, st = C.orderPayState(S, o);
    const allocs = S.allocations.filter(a => a.orderId === id).sort((a, b) => a.seq - b.seq);
    const rets = S.returns.filter(r => r.orderId === id && !r.deleted);
    const credit = o.clientId ? C.clientCredit(S, o.clientId) : 0;
    return h('div', {},
      h('div', { class: 'chips wrap' }, o.status === 'pending' ? h('span', { class: 'badge pending' }, 'En attente — sortie prévue') : h('span', { class: 'badge info' }, 'Livrée le ' + C.fmtDate(o.deliveredDate)), payBadge(st)),
      h('div', { class: 'card', style: 'margin-top:10px' },
        kv('Date de commande', C.fmtDate(o.date, { day: 'numeric', month: 'long', year: 'numeric' })), kv('Client', clientName(o.clientId)), kv('Adresse', o.address || '—'),
        o.lines.map(l => kv(`${P(l.productId)?.name} · ${C.fmtQty(l.qty, P(l.productId)?.unit)}`, eur(l.price))),
        rets.map(r => kv(`Retour ${P(r.productId)?.name} · ${C.fmtQty(r.qty, P(r.productId)?.unit)}${r.restock ? ' (remis en stock)' : ''}`, '−' + eur(r.amount))),
        kv('Montant facturé', eur(billed)), kv('Réglé', eur(paid)), kv('Reste à régler', eur(due), 'total')),
      allocs.length > 0 && h('h2', {}, 'Règlements affectés'),
      allocs.length > 0 && h('div', { class: 'card' }, allocs.map(a => {
        const p = S.payments.find(x => x.id === a.paymentId); const off = a.cancelled || p?.cancelled;
        return h('div', { class: 'row' + (off ? ' struck' : '') }, h('span', { class: 'ico ' + (off ? '' : 'paid') }, icon('cash')),
          h('span', { class: 'mid' }, h('b', {}, `${C.METHODS[p.method]} · ${C.fmtDate(a.date)}`), h('small', {}, off ? 'Annulé : ' + (p.cancelled ? p.cancelReason : a.cancelReason) : p.date === a.date && p.amount === a.amount ? 'Encaissement direct' : `Affectation (règlement du ${C.fmtDate(p.date)})`)),
          h('span', { class: 'right' }, h('b', { class: 'amt' }, eur(a.amount)), !off && h('button', { class: 'btn sm danger', onclick: () => cancelPaymentFlow(p, a) }, 'Annuler')));
      })),
      o.clientId && credit > 0 && due > 0 && h('div', { class: 'check', style: 'margin-top:12px' }, icon('info'), h('span', {}, `Acompte non affecté disponible : ${eur(credit)}. L’affecter réduit le reste à régler sans créer de nouvel encaissement.`)),
      h('div', { class: 'btns' },
        o.status === 'pending' && h('button', { class: 'btn primary', onclick: () => deliverFlow(o) }, icon('check'), 'Livrer'),
        due > 0 && h('button', { class: 'btn' + (o.status === 'delivered' ? ' primary' : ''), onclick: () => payFlow(o.clientId, o.id) }, icon('cash'), 'Encaisser'),
        o.clientId && credit > 0 && due > 0 && h('button', { class: 'btn', onclick: () => allocFlow(o, Math.min(credit, due)) }, 'Utiliser l’acompte'),
        o.status === 'delivered' && h('button', { class: 'btn', onclick: () => returnFlow(o) }, 'Retour client'),
        h('button', { class: 'btn', onclick: () => editOrderFlow(o) }, 'Modifier'),
        o.status === 'delivered' && !rets.length && h('button', { class: 'btn', onclick: async () => { if (await ask({ title: 'Annuler la livraison ?', text: 'Le stock physique sera rétabli et la vente redeviendra une sortie prévue.' })) exec('undeliverOrder', { id }, 'Livraison annulée'); } }, 'Annuler la livraison'),
        h('button', { class: 'btn danger', onclick: async () => { if (await ask({ title: 'Mettre en corbeille ?', text: 'La commande sort des calculs (stock, CA, créances). Ses règlements redeviennent des acomptes. Restauration possible depuis la Corbeille.', ok: 'Corbeille', danger: true })) exec('trashOrder', { id }, 'Commande placée dans la corbeille'); } }, icon('trash'), 'Corbeille')));
  });
}
async function deliverFlow(o) {
  const d = await ask({ title: 'Confirmer la livraison', text: 'La sortie prévue devient une sortie physique de stock. La vente est comptabilisée à cette date.', ok: 'Livrer', input: { label: 'Date de livraison', type: 'date', value: today() > o.date ? today() : o.date } });
  if (d) exec('deliverOrder', { id: o.id, date: d }, 'Commande livrée — stock mis à jour');
}
async function allocFlow(o, amount) {
  const v = await ask({ title: 'Affecter l’acompte', text: `Aucun nouvel encaissement ne sera créé : ${eur(amount)} d’acompte déjà reçu seront affectés à cette commande.`, ok: 'Confirmer l’affectation', input: { label: 'Montant à affecter (€)', inputmode: 'decimal', value: (amount / 100).toFixed(2).replace('.', ',') } });
  if (v === false) return; const c = C.parseEUR(v); if (!(c > 0)) return toast('Montant invalide', 'bad');
  exec('allocateCredit', { clientId: o.clientId, orderId: o.id, amount: c, date: today() }, 'Acompte affecté');
}
async function cancelPaymentFlow(p, a) {
  const direct = p.date === a.date && p.amount === a.amount;
  if (direct || await ask({ title: 'Que faut-il annuler ?', text: 'Annuler seulement l’affectation (l’argent reste un acompte du client), ou annuler le règlement lui-même (l’argent n’a pas été reçu) ?', ok: 'Annuler le règlement' }) ) {
    const why = await ask({ title: 'Annuler le règlement', text: 'L’opération reste visible, barrée, avec son motif. La caisse et la créance sont corrigées.', ok: 'Annuler le règlement', danger: true, input: { label: 'Motif (obligatoire)', placeholder: 'ex. erreur de saisie' } });
    if (why !== false) exec('cancelPayment', { id: p.id, reason: why }, 'Règlement annulé (tracé)');
  } else if (await ask({ title: 'Annuler l’affectation ?', text: 'Le montant redevient un acompte non affecté.', ok: 'Annuler l’affectation', danger: true })) exec('cancelAllocation', { id: a.id, reason: 'Annulée par l’utilisateur' }, 'Affectation annulée');
}
function returnFlow(o) {
  const st = { productId: o.lines[0].productId, qty: '', amount: '', restock: true };
  const sh = sheet('Retour client', () => {
    const p = P(st.productId), [uL, uF] = unitOpts(p.unit)[0];
    return h('div', {},
      h('p', { class: 'muted', style: 'margin-top:0' }, 'Le retour réduit le chiffre d’affaires et le montant facturé. Si le client avait déjà payé, le trop-perçu devient un acompte (remboursable).'),
      field('Produit', h('select', { class: 'input', onchange: e => { st.productId = e.target.value; drawSheet(sh); } }, [...new Set(o.lines.map(l => l.productId))].map(id => h('option', { value: id, selected: id === st.productId }, P(id).name)))),
      h('div', { class: 'inrow' }, field(`Quantité (${uL})`, h('input', { class: 'input', inputmode: 'decimal', value: st.qty, oninput: e => (st.qty = e.target.value) })), field('Montant remboursé/déduit (€)', h('input', { class: 'input', inputmode: 'decimal', value: st.amount, oninput: e => (st.amount = e.target.value) }))),
      h('label', { class: 'check' }, h('input', { type: 'checkbox', checked: st.restock, onchange: e => (st.restock = e.target.checked) }), h('span', {}, 'Remettre en stock (sinon : perte valorisée au coût de sortie)')),
      h('button', { class: 'btn primary block', style: 'margin-top:12px', onclick: () => {
        const r = exec('addReturn', { date: today(), orderId: o.id, productId: st.productId, qty: num(st.qty) * uF, amount: C.parseEUR(st.amount || '0'), restock: st.restock }, 'Retour enregistré');
        if (r.ok) closeSheet(sh);
      } }, 'Enregistrer le retour'));
  });
}
function editOrderFlow(o) {
  const st = { date: o.date, address: o.address, lines: o.lines.map(l => ({ ...l, priceTxt: (l.price / 100).toFixed(2).replace('.', ','), qtyTxt: String(l.qty) })) };
  const sh = sheet('Modifier la commande', () => h('div', {},
    field('Date', h('input', { class: 'input', type: 'date', value: st.date, onchange: e => (st.date = e.target.value) })),
    field('Adresse', h('input', { class: 'input', value: st.address, oninput: e => (st.address = e.target.value) })),
    st.lines.map(l => h('div', { class: 'card' }, h('b', {}, P(l.productId).name), h('div', { class: 'inrow' },
      field(`Quantité (${P(l.productId).unit})`, h('input', { class: 'input', inputmode: 'decimal', value: l.qtyTxt, oninput: e => (l.qtyTxt = e.target.value) })),
      field('Prix final (€)', h('input', { class: 'input', inputmode: 'decimal', value: l.priceTxt, oninput: e => (l.priceTxt = e.target.value) }))))),
    h('p', { class: 'faint', style: 'font-size:12px' }, 'Le prix n’est modifiable que sur la commande : le catalogue n’est pas changé. Toute modification est revérifiée (stock, règlements déjà affectés).'),
    h('button', { class: 'btn primary block', onclick: async () => {
      if (!(await ask({ title: 'Enregistrer les modifications ?', text: 'Les stocks, créances et statistiques seront recalculés.' }))) return;
      const r = exec('updateOrder', { id: o.id, date: st.date, address: st.address, lines: st.lines.map(l => ({ productId: l.productId, qty: num(l.qtyTxt), price: C.parseEUR(l.priceTxt) })) }, 'Commande modifiée');
      if (r.ok) closeSheet(sh);
    } }, 'Enregistrer')));
}

// ===== ENCAISSEMENT =====
function payFlow(clientId, orderId = null) {
  const st = { clientId, amount: '', method: 'cash', mode: orderId ? 'order' : 'fifo', date: today() };
  if (orderId) { const o = S.orders.find(x => x.id === orderId); st.amount = (C.orderDue(S, o) / 100).toFixed(2).replace('.', ','); }
  const sh = sheet('Encaisser un règlement', () => {
    const dues = st.clientId ? S.orders.filter(o => !o.deleted && o.clientId === st.clientId && C.orderDue(S, o) > 0).sort((a, b) => (a.date < b.date ? -1 : 1)) : [];
    return h('div', {},
      !orderId && field('Client', clientSelect(st.clientId, v => { st.clientId = v; drawSheet(sh); }, false)),
      h('div', { class: 'inrow' }, field('Montant reçu (€)', h('input', { class: 'input', inputmode: 'decimal', value: st.amount, oninput: e => (st.amount = e.target.value) })), field('Date', h('input', { class: 'input', type: 'date', value: st.date, onchange: e => (st.date = e.target.value) }))),
      field('Mode', seg(Object.entries(C.METHODS), st.method, v => { st.method = v; drawSheet(sh); })),
      !orderId && field('Affectation', seg([['fifo', 'Aux plus anciennes'], ['none', 'Garder en acompte']], st.mode, v => { st.mode = v; drawSheet(sh); })),
      !orderId && st.clientId && h('p', { class: 'faint', style: 'font-size:12px' }, dues.length ? `${dues.length} commande(s) à régler, ${eur(dues.reduce((t, o) => t + C.orderDue(S, o), 0))} au total.` : 'Aucune commande à régler : le montant restera en acompte.'),
      h('button', { class: 'btn primary block', onclick: () => {
        const amount = C.parseEUR(st.amount); if (!(amount > 0)) return toast('Montant invalide', 'bad');
        if (!st.clientId) return toast('Choisissez un client', 'bad');
        let left = amount; const allocations = [];
        const targets = orderId ? [S.orders.find(o => o.id === orderId)] : st.mode === 'fifo' ? dues : [];
        for (const o of targets) { if (!left) break; const take = Math.min(left, C.orderDue(S, o)); if (take > 0) { allocations.push({ orderId: o.id, amount: take }); left -= take; } }
        const r = exec('addPayment', { date: st.date, clientId: st.clientId, amount, method: st.method, allocations }, left > 0 ? `Encaissé — ${eur(left)} en acompte` : 'Encaissement enregistré');
        if (r.ok) closeSheet(sh);
      } }, 'Enregistrer l’encaissement'));
  });
}

// ===== AJOUTER =====
const num = v => parseFloat(String(v).replace(',', '.')) || 0;
const field = (label, input) => h('label', { class: 'field' }, h('span', {}, label), input);
const seg = (opts, cur, on) => h('div', { class: 'seg' }, opts.map(([k, l]) => h('button', { type: 'button', class: k === cur ? 'on' : '', onclick: () => on(k) }, l)));
const unitOpts = u => (u === 'g' ? [['g', 1], ['kg', 1000]] : u === 'mL' ? [['mL', 1], ['L', 1000]] : [['u', 1]]);
function clientSelect(cur, on, allowAnon = true) {
  return h('select', { class: 'input', onchange: e => on(e.target.value || null) },
    allowAnon ? h('option', { value: '' }, 'Vente anonyme (règlement immédiat)') : h('option', { value: '' }, '— Choisir —'),
    liveClients().map(c => h('option', { value: c.id, selected: c.id === cur }, c.name + (c.phone ? ' · ' + c.phone : ''))));
}
function newDraft() { return { clientId: null, address: '', cat: '', productId: null, qtyTxt: '', unit: null, priceTxt: '', lines: [], status: 'delivered', pay: 'full', payTxt: '', method: 'cash', useCredit: false, date: today() }; }
function addTab() {
  return h('div', {},
    h('h1', {}, 'Ajouter'),
    h('div', { class: 'seg', style: 'margin:10px 0 14px' }, [['sale', 'Commande'], ['pay', 'Encaissement'], ['restock', 'Réassort'], ['expense', 'Dépense']].map(([k, l]) => h('button', { class: ui.addMode === k ? 'on' : '', onclick: () => { ui.addMode = k; render(); } }, l))),
    ui.addMode === 'sale' ? saleForm() : ui.addMode === 'pay' ? h('div', { class: 'card' }, h('p', { class: 'muted', style: 'margin:0 0 10px' }, 'Enregistrer de l’argent reçu d’un client : affecté aux commandes les plus anciennes ou conservé en acompte.'), h('button', { class: 'btn primary block', onclick: () => payFlow(null) }, icon('cash'), 'Nouvel encaissement')) : ui.addMode === 'restock' ? restockForm() : expenseForm());
}
function saleForm() {
  const d = ui.draft || (ui.draft = newDraft());
  const cats = [...new Set(S.products.filter(p => !p.archived).map(p => p.category).filter(Boolean))];
  const prods = S.products.filter(p => !p.archived && (!d.cat || p.category === d.cat));
  const p = d.productId && P(d.productId);
  const units = p ? unitOpts(p.unit) : [];
  if (p && !units.some(u => u[0] === d.unit)) d.unit = units[0][0];
  const total = d.lines.reduce((t, l) => t + l.price, 0);
  const credit = d.clientId ? C.clientCredit(S, d.clientId) : 0;
  const dups = d.newClient ? C.findDuplicates(S, d.newClient) : [];
  const v = p && sv().find(x => x.product.id === p.id);
  return h('div', {},
    h('div', { class: 'card' },
      field('Client', d.newClient ? h('div', {},
        h('input', { class: 'input', placeholder: 'Nom du client', value: d.newClient.name, oninput: e => { d.newClient.name = e.target.value; }, onchange: () => render() }),
        h('div', { class: 'inrow', style: 'margin-top:8px' }, h('input', { class: 'input', placeholder: 'Téléphone', inputmode: 'tel', value: d.newClient.phone, oninput: e => (d.newClient.phone = e.target.value), onchange: () => render() }), h('input', { class: 'input', placeholder: 'Adresse', value: d.newClient.address, oninput: e => (d.newClient.address = e.target.value) })),
        dups.length > 0 && h('div', { class: 'banner' }, icon('info'), h('span', {}, 'Fiche similaire existante : ', dups.map(c => h('button', { style: 'text-decoration:underline;margin-right:8px', onclick: () => { d.clientId = c.id; d.address = c.address; d.newClient = null; render(); } }, `utiliser « ${c.name} »`)))),
        h('div', { class: 'btns' }, h('button', { class: 'btn sm', onclick: () => { d.newClient = null; render(); } }, 'Annuler'), h('button', { class: 'btn sm primary', onclick: () => {
          const r = exec('addClient', d.newClient); if (r.ok) { d.clientId = r.result; d.address = d.newClient.address; d.newClient = null; render(); }
        } }, 'Créer la fiche')))
        : h('div', { class: 'inrow' }, clientSelect(d.clientId, id => { d.clientId = id; d.address = id ? CL(id).address : ''; if (!id) d.pay = 'full'; d.useCredit = false; render(); }), h('button', { class: 'btn narrow', onclick: () => { d.newClient = { name: '', phone: '', address: '' }; render(); } }, '+ Client'))),
      field('Adresse de livraison', h('input', { class: 'input', placeholder: 'Adresse', value: d.address, oninput: e => (d.address = e.target.value) }))),
    h('div', { class: 'card' },
      h('div', { class: 'chips' }, h('button', { class: 'chip' + (!d.cat ? ' on' : ''), onclick: () => { d.cat = ''; render(); } }, 'Toutes catégories'), cats.map(c => h('button', { class: 'chip' + (d.cat === c ? ' on' : ''), onclick: () => { d.cat = c; render(); } }, c))),
      field('Produit / service', h('select', { class: 'input', onchange: e => { d.productId = e.target.value || null; d.qtyTxt = ''; d.priceTxt = ''; render(); } }, h('option', { value: '' }, '— Choisir dans le catalogue —'), prods.map(x => h('option', { value: x.id, selected: x.id === d.productId }, x.name)))),
      p && v && h('p', { class: 'faint', style: 'font-size:12px;margin:-4px 0 6px' }, `Disponible : ${C.fmtQty(v.available, p.unit)} · physique ${C.fmtQty(v.physical, p.unit)} · réservé ${C.fmtQty(v.reserved, p.unit)}`),
      p && p.presets.length > 0 && h('div', { class: 'chips wrap', style: 'margin-bottom:6px' }, p.presets.map(ps => h('button', { class: 'chip', onclick: () => { const big = units.length > 1 && ps.qty >= 1000 && ps.qty % 1000 === 0; d.unit = big ? units[1][0] : units[0][0]; d.qtyTxt = String(big ? ps.qty / 1000 : ps.qty); d.priceTxt = (ps.price / 100).toFixed(2).replace('.', ','); render(); } }, `${C.fmtQty(ps.qty, p.unit)} — ${eur(ps.price)}`))),
      p && h('div', { class: 'inrow' },
        field('Quantité', h('input', { class: 'input', inputmode: 'decimal', value: d.qtyTxt, oninput: e => (d.qtyTxt = e.target.value) })),
        units.length > 1 ? h('label', { class: 'field narrow' }, h('span', {}, 'Unité'), seg(units.map(u => [u[0], u[0]]), d.unit, u => { d.unit = u; render(); })) : null,
        field('Prix final (€)', h('input', { class: 'input', inputmode: 'decimal', placeholder: '0,00', value: d.priceTxt, oninput: e => (d.priceTxt = e.target.value) }))),
      p && h('button', { class: 'btn block', onclick: () => {
        const f = units.find(u => u[0] === d.unit)[1], qty = num(d.qtyTxt) * f, price = C.parseEUR(d.priceTxt);
        if (!(qty > 0)) return toast('Quantité invalide', 'bad'); if (!(price >= 0)) return toast('Prix invalide (ex. 12,50)', 'bad');
        d.lines.push({ productId: p.id, qty, price }); d.productId = null; d.qtyTxt = ''; d.priceTxt = ''; render();
      } }, icon('plus'), 'Ajouter cette ligne'),
      d.lines.length > 0 && h('div', { style: 'margin-top:12px' }, d.lines.map((l, i) => h('div', { class: 'line-item' }, h('div', { class: 'mid' }, h('b', {}, P(l.productId).name), h('small', {}, C.fmtQty(l.qty, P(l.productId).unit))), h('b', { class: 'amt' }, eur(l.price)), h('button', { class: 'iconbtn', 'aria-label': 'Retirer', onclick: () => { d.lines.splice(i, 1); render(); } }, icon('x')))), kv('Total', eur(total), 'total'))),
    d.lines.length > 0 && h('div', { class: 'card' },
      field('Livraison', seg([['delivered', 'Livrée maintenant'], ['pending', 'En attente']], d.status, v => { d.status = v; render(); })),
      field('Règlement', seg(d.clientId ? [['full', 'Immédiat'], ['partial', 'Partiel'], ['none', 'Différé']] : [['full', 'Immédiat (obligatoire)']], d.pay, v => { d.pay = v; render(); })),
      d.pay === 'partial' && field('Montant reçu maintenant (€)', h('input', { class: 'input', inputmode: 'decimal', value: d.payTxt, oninput: e => (d.payTxt = e.target.value) })),
      d.pay !== 'none' && field('Mode', seg(Object.entries(C.METHODS), d.method, v => { d.method = v; render(); })),
      credit > 0 && h('label', { class: 'check' }, h('input', { type: 'checkbox', checked: d.useCredit, onchange: e => { d.useCredit = e.target.checked; render(); } }), h('span', {}, `Ce client a ${eur(credit)} d’acompte non affecté. L’utiliser pour cette commande ? (confirmation demandée, aucun nouvel encaissement)`)),
      field('Date', h('input', { class: 'input', type: 'date', value: d.date, onchange: e => (d.date = e.target.value) })),
      h('button', { class: 'btn primary block', onclick: recapFlow }, 'Voir le récapitulatif')));
}
function recapFlow() {
  const d = ui.draft, total = d.lines.reduce((t, l) => t + l.price, 0);
  const credit = d.clientId && d.useCredit ? Math.min(C.clientCredit(S, d.clientId), total) : 0;
  const payNow = d.pay === 'full' ? total - credit : d.pay === 'partial' ? C.parseEUR(d.payTxt) : 0;
  if (d.pay === 'partial' && !(payNow > 0 && payNow < total - credit)) return toast('Montant partiel invalide : il doit être inférieur au reste à payer.', 'bad');
  const due = total - credit - payNow;
  const sh = sheet('Récapitulatif', () => h('div', {},
    h('div', { class: 'card hl' }, kv('Client', clientName(d.clientId)), kv('Adresse', d.address || '—'), kv('Date', C.fmtDate(d.date, { day: 'numeric', month: 'long', year: 'numeric' })),
      d.lines.map(l => kv(`${P(l.productId).name} · ${C.fmtQty(l.qty, P(l.productId).unit)}`, eur(l.price))), kv('Total commande', eur(total), 'total')),
    h('h2', {}, 'Impacts'),
    h('div', { class: 'card' },
      d.lines.map(l => kv('Stock ' + P(l.productId).name, d.status === 'delivered' ? `−${C.fmtQty(l.qty, P(l.productId).unit)} physique` : `+${C.fmtQty(l.qty, P(l.productId).unit)} réservé (sortie prévue)`)),
      payNow > 0 && kv(d.method === 'cash' ? 'Espèces disponibles' : 'Compte bancaire', '+' + eur(payNow)),
      credit > 0 && kv('Acompte utilisé (sans encaissement)', '−' + eur(credit)),
      kv(d.status === 'delivered' ? 'Créance client' : 'Reste à régler (à la livraison : créance)', due > 0 ? '+' + eur(due) : 'aucune'),
      kv('Chiffre d’affaires', d.status === 'delivered' ? '+' + eur(total) + ' aujourd’hui' : 'comptabilisé à la livraison')),
    h('div', { class: 'btns' }, h('button', { class: 'btn', onclick: () => closeSheet(sh) }, 'Corriger'), h('button', { class: 'btn primary', onclick: async () => {
      if (credit > 0 && !(await ask({ title: 'Confirmer l’utilisation de l’acompte', text: `${eur(credit)} d’acompte déjà encaissé seront affectés à cette commande. Aucun nouvel encaissement ne sera créé.`, ok: 'Confirmer' }))) return;
      const r = exec('addOrder', { date: d.date, clientId: d.clientId, address: d.address, lines: d.lines, status: d.status, pay: payNow > 0 ? { amount: payNow, method: d.method } : null, useCredit: credit }, 'Commande enregistrée');
      if (r.ok) { closeSheet(sh); ui.draft = newDraft(); render(); }
    } }, 'Valider la commande'))));
}
function restockForm(preset = {}) {
  const st = ui.rs || (ui.rs = { supplierId: S.suppliers[0]?.id, productId: preset.productId || S.products[0]?.id, qtyTxt: '', unit: null, mode: 'total', costTxt: '', status: 'received', paid: false, method: 'transfer', date: today() });
  const p = P(st.productId); if (!p) return h('div', { class: 'card empty' }, 'Créez d’abord un produit (onglet Stocks).');
  const units = unitOpts(p.unit); if (!units.some(u => u[0] === st.unit)) st.unit = units[units.length - 1][0];
  const f = units.find(u => u[0] === st.unit)[1], qty = num(st.qtyTxt) * f, cost = C.parseEUR(st.costTxt);
  const total = st.mode === 'total' ? cost : Math.round(cost * num(st.qtyTxt));
  const unitCost = st.mode === 'total' ? (num(st.qtyTxt) ? cost / num(st.qtyTxt) : 0) : cost;
  return h('div', { class: 'card' },
    field('Fournisseur', h('div', { class: 'inrow' }, h('select', { class: 'input', onchange: e => { st.supplierId = e.target.value; } }, S.suppliers.map(x => h('option', { value: x.id, selected: x.id === st.supplierId }, x.name))),
      h('button', { class: 'btn narrow', onclick: async () => { const n = await ask({ title: 'Nouveau fournisseur', input: { label: 'Nom' }, ok: 'Créer' }); if (n) { const r = exec('addSupplier', { name: n }); if (r.ok) { st.supplierId = r.result; render(); } } } }, '+ Fourn.'))),
    field('Produit', h('select', { class: 'input', onchange: e => { st.productId = e.target.value; render(); } }, S.products.map(x => h('option', { value: x.id, selected: x.id === st.productId }, x.name)))),
    h('div', { class: 'inrow' }, field('Quantité', h('input', { class: 'input', inputmode: 'decimal', value: st.qtyTxt, oninput: e => (st.qtyTxt = e.target.value), onchange: render })), units.length > 1 && h('label', { class: 'field narrow' }, h('span', {}, 'Unité'), seg(units.map(u => [u[0], u[0]]), st.unit, u => { st.unit = u; render(); }))),
    field('Saisie du coût', seg([['total', 'Prix total d’achat'], ['unit', `Coût par ${st.unit}`]], st.mode, m => { st.mode = m; render(); })),
    field(st.mode === 'total' ? 'Prix total (€)' : `Coût unitaire (€ / ${st.unit})`, h('input', { class: 'input', inputmode: 'decimal', value: st.costTxt, oninput: e => (st.costTxt = e.target.value), onchange: render })),
    qty > 0 && cost >= 0 && h('div', { class: 'banner info' }, icon('arrows'), h('span', {}, `Conversion automatique : total ${eur(total)} · soit ${eur(Math.round(unitCost * 100) / 100 * 1)} / ${st.unit}`)),
    field('Statut', seg([['received', 'Reçu (entre en stock)'], ['ordered', 'Commandé (entrée prévue)']], st.status, v => { st.status = v; render(); })),
    h('label', { class: 'check' }, h('input', { type: 'checkbox', checked: st.paid, onchange: e => { st.paid = e.target.checked; render(); } }), h('span', {}, 'Payé maintenant au fournisseur (sinon : dette fournisseur à réception)')),
    st.paid && field('Mode', seg(Object.entries(C.METHODS), st.method, v => { st.method = v; render(); })),
    field('Date', h('input', { class: 'input', type: 'date', value: st.date, onchange: e => (st.date = e.target.value) })),
    h('button', { class: 'btn primary block', onclick: () => {
      if (!(qty > 0) || !(total >= 0) || Number.isNaN(cost)) return toast('Quantité ou coût invalide', 'bad');
      const r = exec('addPurchase', { date: st.date, supplierId: st.supplierId, productId: p.id, qty, totalCost: total, status: st.status }, st.status === 'received' ? 'Réassort reçu — stock et coût moyen mis à jour' : 'Réassort commandé — entrée prévue');
      if (r.ok && st.paid && total > 0) exec('addSupplierPayment', { date: st.date, supplierId: st.supplierId, amount: total, method: st.method });
      if (r.ok) { ui.rs = null; render(); }
    } }, 'Enregistrer le réassort'));
}
function expenseForm() {
  const st = ui.ex || (ui.ex = { label: '', category: 'Frais', amountTxt: '', method: 'cash', date: today() });
  return h('div', { class: 'card' },
    field('Libellé', h('input', { class: 'input', placeholder: 'ex. Carburant', value: st.label, oninput: e => (st.label = e.target.value) })),
    h('div', { class: 'inrow' }, field('Montant (€)', h('input', { class: 'input', inputmode: 'decimal', value: st.amountTxt, oninput: e => (st.amountTxt = e.target.value) })), field('Catégorie', h('input', { class: 'input', value: st.category, oninput: e => (st.category = e.target.value) }))),
    field('Payé en', seg(Object.entries(C.METHODS), st.method, v => { st.method = v; render(); })),
    field('Date', h('input', { class: 'input', type: 'date', value: st.date, onchange: e => (st.date = e.target.value) })),
    h('p', { class: 'faint', style: 'font-size:12px' }, 'Les achats de marchandises passent par « Réassort » : ils deviennent du stock (coût des ventes à la sortie), pas une dépense immédiate.'),
    h('button', { class: 'btn primary block', onclick: () => { const r = exec('addExpense', { date: st.date, label: st.label, category: st.category, amount: C.parseEUR(st.amountTxt), method: st.method }, 'Dépense enregistrée'); if (r.ok) { ui.ex = null; render(); } } }, 'Enregistrer la dépense'));
}

// ===== STOCKS =====
function stocksTab() {
  const all = sv(), q = C.normName(ui.sq);
  const cats = [...new Set(S.products.map(p => p.category).filter(Boolean))];
  const list = all.filter(v => !v.product.archived && (!ui.scat || v.product.category === ui.scat) && (!q || C.normName(v.product.name).includes(q)));
  const value = all.reduce((t, v) => t + v.value, 0), incoming = S.purchases.filter(a => !a.deleted && a.status === 'ordered');
  return h('div', {},
    h('h1', {}, 'Stocks'), h('p', { class: 'sub' }, 'Physique, réservé, disponible, prévisionnel — valorisé au coût moyen pondéré.'),
    h('div', { class: 'grid2' }, kpi('Valeur du stock (coût)', eur(value), 'n’est pas de la trésorerie', { big: true }), kpi('Entrées prévues', String(incoming.length), eur(incoming.reduce((t, a) => t + a.totalCost, 0)) + ' commandés'),
      kpi('Réservé (commandes)', String(all.filter(v => v.reserved > 0).length) + ' produit(s)', 'sorties prévues'), kpi('Alertes', String(all.filter(v => v.low).length), 'disponible ≤ seuil', { cls: all.some(v => v.low) ? 'warn' : '' })),
    h('div', { class: 'inrow', style: 'margin-top:14px' }, h('input', { class: 'input', type: 'search', placeholder: 'Rechercher un produit', value: ui.sq, onchange: e => { ui.sq = e.target.value; render(); } }), h('button', { class: 'btn narrow', onclick: () => productFlow() }, '+ Produit')),
    h('div', { class: 'chips', style: 'margin:10px 0' }, h('button', { class: 'chip' + (!ui.scat ? ' on' : ''), onclick: () => { ui.scat = ''; render(); } }, 'Toutes'), cats.map(c => h('button', { class: 'chip' + (ui.scat === c ? ' on' : ''), onclick: () => { ui.scat = c; render(); } }, c))),
    list.length ? list.map(stockCard) : h('div', { class: 'card empty' }, 'Aucun produit.'));
}
function stockCard(v) {
  const p = v.product, u = p.unit, base = Math.max(v.physical + v.incoming, 1e-9);
  const per = u === 'u' ? 1 : 1000, pu = u === 'g' ? 'kg' : u === 'mL' ? 'L' : 'u';
  return h('button', { class: 'card prod', onclick: () => openProduct(p.id) },
    h('div', { class: 'head' }, h('b', {}, p.name), v.low && h('span', { class: 'badge partial' }, 'Seuil'), h('span', { class: 'phys num' }, C.fmtQty(v.physical, u))),
    h('div', { class: 'faint', style: 'font-size:12px' }, (p.category || 'Sans catégorie') + ' · stock physique'),
    h('div', { class: 'bar', title: 'disponible / réservé / entrées prévues' }, h('i', { class: 'a', style: `width:${Math.max(0, v.available) / base * 100}%` }), h('i', { class: 'r', style: `width:${v.reserved / base * 100}%` }), h('i', { class: 'n', style: `width:${v.incoming / base * 100}%` })),
    h('div', { class: 'mini' },
      h('div', {}, h('span', {}, 'Disponible'), h('b', {}, C.fmtQty(v.available, u))), h('div', {}, h('span', {}, 'Réservé'), h('b', {}, C.fmtQty(v.reserved, u))), h('div', {}, h('span', {}, 'Prévisionnel'), h('b', {}, C.fmtQty(v.forecast, u))),
      h('div', {}, h('span', {}, `Coût moyen /${pu}`), h('b', {}, eur(Math.round(v.cmp * per)))), h('div', {}, h('span', {}, `Prix moyen /${pu}`), h('b', {}, v.avgPrice ? eur(Math.round(v.avgPrice * per)) : '—')), h('div', {}, h('span', {}, 'Valeur'), h('b', {}, eur(v.value)))));
}
function openProduct(id) {
  sheet(() => P(id)?.name || 'Produit', () => {
    const v = sv().find(x => x.product.id === id); if (!v) return null;
    const p = v.product, u = p.unit, per = u === 'u' ? 1 : 1000, pu = u === 'g' ? 'kg' : u === 'mL' ? 'L' : 'u';
    const ev = an().L.events.filter(e => e.productId === id).slice(-25).reverse();
    const orderedP = S.purchases.filter(a => !a.deleted && a.productId === id && a.status === 'ordered');
    const LBL = { in: 'Réassort reçu', init: 'Stock initial', out: 'Vente livrée', ret: 'Retour client', adj: 'Ajustement' };
    return h('div', {},
      h('div', { class: 'grid3' }, kpi('Physique', C.fmtQty(v.physical, u)), kpi('Réservé', C.fmtQty(v.reserved, u)), kpi('Disponible', C.fmtQty(v.available, u))),
      h('div', { class: 'grid3', style: 'margin-top:8px' }, kpi('Entrées prévues', C.fmtQty(v.incoming, u)), kpi('Prévisionnel', C.fmtQty(v.forecast, u)), kpi('Valeur', eur(v.value))),
      h('div', { class: 'card', style: 'margin-top:10px' },
        kv(`Coût d’achat moyen pondéré / ${pu}`, eur(Math.round(v.cmp * per))), kv(`Prix de vente moyen pondéré / ${pu}`, v.avgPrice ? eur(Math.round(v.avgPrice * per)) : '—'),
        kv(`Marge unitaire / ${pu}`, v.avgPrice ? eur(Math.round(v.unitMargin * per)) : '—'), kv('Taux de marque (marge / prix de vente)', C.fmtPct(v.marginRate)), kv('Taux de marge (marge / coût)', C.fmtPct(v.markupRate)),
        kv('Vendu (net des retours)', C.fmtQty(v.soldQty, u)), kv('CA cumulé', eur(v.revenue))),
      orderedP.length > 0 && h('h2', {}, 'Réassorts en attente de réception'),
      orderedP.map(a => h('div', { class: 'line-item' }, h('div', { class: 'mid' }, h('b', {}, `${C.fmtQty(a.qty, u)} · ${eur(a.totalCost)}`), h('small', {}, `${supName(a.supplierId)} · commandé le ${C.fmtDate(a.date)}`)),
        h('button', { class: 'btn sm primary', onclick: async () => { const d = await ask({ title: 'Confirmer la réception', text: 'Le stock physique augmente et le coût moyen pondéré est recalculé. La dette fournisseur naît à la réception.', ok: 'Réception confirmée', input: { label: 'Date de réception', type: 'date', value: today() } }); if (d) exec('receivePurchase', { id: a.id, date: d }, 'Réassort reçu'); } }, 'Réceptionner'))),
      h('div', { class: 'btns' },
        h('button', { class: 'btn primary', onclick: () => { closeAllSheets(); ui.rs = null; ui.addMode = 'restock'; ui.tab = 'add'; ui.view = null; render(); ui.rs = null; restockPreset(id); } }, 'Réassort'),
        h('button', { class: 'btn', onclick: () => adjustFlow(v) }, 'Ajustement / inventaire'),
        h('button', { class: 'btn', onclick: () => productFlow(p) }, 'Modifier')),
      h('h2', {}, 'Mouvements récents'),
      h('div', { class: 'card' }, ev.length ? ev.map(e => kv(`${C.fmtDate(e.date)} · ${LBL[e.type]}`, `${e.type === 'out' || (e.type === 'adj' && e.qty < 0) ? '−' : '+'}${C.fmtQty(Math.abs(e.qty), u)} · ${eur(Math.round(Math.abs(e.cost || 0)))}`)) : h('div', { class: 'empty' }, 'Aucun mouvement physique.')));
  });
}
function restockPreset(productId) { ui.rs = null; const st = { supplierId: S.suppliers[0]?.id, productId, qtyTxt: '', unit: null, mode: 'total', costTxt: '', status: 'received', paid: false, method: 'transfer', date: today() }; ui.rs = st; render(); }
function adjustFlow(v) {
  const p = v.product, units = unitOpts(p.unit);
  const st = { mode: 'count', qtyTxt: '', unit: units[units.length - 1][0], reason: 'casse', note: '' };
  const sh = sheet('Ajustement de stock', () => {
    const f = units.find(u => u[0] === st.unit)[1];
    const target = num(st.qtyTxt) * f, diff = st.mode === 'count' ? target - v.physical : -target;
    return h('div', {},
      field('Type', seg([['count', 'Inventaire (quantité comptée)'], ['loss', 'Casse / perte']], st.mode, m => { st.mode = m; drawSheet(sh); })),
      h('div', { class: 'inrow' }, field(st.mode === 'count' ? 'Quantité réellement comptée' : 'Quantité perdue', h('input', { class: 'input', inputmode: 'decimal', value: st.qtyTxt, oninput: e => (st.qtyTxt = e.target.value), onchange: () => drawSheet(sh) })), units.length > 1 && h('label', { class: 'field narrow' }, h('span', {}, 'Unité'), seg(units.map(u => [u[0], u[0]]), st.unit, u => { st.unit = u; drawSheet(sh); }))),
      st.mode === 'loss' && field('Motif', seg([['casse', 'Casse'], ['perte', 'Perte'], ['autre', 'Autre']], st.reason, r => { st.reason = r; drawSheet(sh); })),
      field('Note', h('input', { class: 'input', value: st.note, oninput: e => (st.note = e.target.value) })),
      st.qtyTxt && h('div', { class: 'banner info' }, icon('info'), h('span', {}, `Écart : ${diff >= 0 ? '+' : '−'}${C.fmtQty(Math.abs(diff), p.unit)} · valorisé au coût moyen : ${eur(Math.round(Math.abs(diff) * v.cmp))} ${diff < 0 ? '(perte en dépenses)' : '(gain)'}`)),
      h('button', { class: 'btn primary block', onclick: async () => {
        if (!diff) return toast('Aucun écart à enregistrer');
        if (!(await ask({ title: 'Confirmer l’ajustement ?', text: 'L’ajustement est tracé et impacte la valeur du stock et le bénéfice.' }))) return;
        const r = exec('addAdjustment', { date: today(), productId: p.id, qty: diff, reason: st.mode === 'count' ? 'inventaire' : st.reason, note: st.note }, 'Ajustement enregistré');
        if (r.ok) closeSheet(sh);
      } }, 'Enregistrer'));
  });
}
function productFlow(p = null) {
  const st = p ? { name: p.name, category: p.category, unit: p.unit, lowStock: String(p.lowStock || ''), presets: p.presets.map(x => ({ qty: String(x.qty), price: (x.price / 100).toFixed(2).replace('.', ',') })) } : { name: '', category: '', unit: 'g', lowStock: '', presets: [] };
  const sh = sheet(p ? 'Modifier le produit' : 'Nouveau produit', () => h('div', {},
    field('Nom', h('input', { class: 'input', value: st.name, oninput: e => (st.name = e.target.value) })),
    field('Catégorie (libre)', h('input', { class: 'input', value: st.category, oninput: e => (st.category = e.target.value) })),
    field('Unité de base', seg([['g', 'Poids (g / kg)'], ['mL', 'Volume (mL / L)'], ['u', 'Unité']], st.unit, u => { st.unit = u; drawSheet(sh); })),
    field(`Seuil d’alerte (en ${st.unit})`, h('input', { class: 'input', inputmode: 'decimal', value: st.lowStock, oninput: e => (st.lowStock = e.target.value) })),
    h('h2', {}, 'Quantités / prix suggérés'),
    st.presets.map((x, i) => h('div', { class: 'inrow', style: 'margin-bottom:6px' }, h('input', { class: 'input', placeholder: `Qté (${st.unit})`, inputmode: 'decimal', value: x.qty, oninput: e => (x.qty = e.target.value) }), h('input', { class: 'input', placeholder: 'Prix €', inputmode: 'decimal', value: x.price, oninput: e => (x.price = e.target.value) }), h('button', { class: 'iconbtn', onclick: () => { st.presets.splice(i, 1); drawSheet(sh); } }, icon('x')))),
    h('button', { class: 'btn sm', onclick: () => { st.presets.push({ qty: '', price: '' }); drawSheet(sh); } }, '+ Suggestion'),
    h('button', { class: 'btn primary block', style: 'margin-top:14px', onclick: () => {
      const args = { name: st.name, category: st.category, unit: st.unit, lowStock: num(st.lowStock), presets: st.presets.filter(x => x.qty).map(x => ({ qty: num(x.qty), price: C.parseEUR(x.price) })) };
      const r = p ? exec('updateProduct', { id: p.id, ...args }, 'Produit modifié') : exec('addProduct', args, 'Produit créé');
      if (r.ok) closeSheet(sh);
    } }, 'Enregistrer')));
}

// ===== STATISTIQUES =====
function statsTab() {
  const A = an(), view = ui.statsView, Pd = C.periodOf(view, ui.anchor), prevP = C.previousPeriod(view, ui.anchor);
  const cur = C.stats(A, Pd.from, Pd.to), prev = C.stats(A, prevP.from, prevP.to);
  const chartView = view === 'day' ? 'week' : view;
  const ser = C.series(A, chartView, ui.anchor), prevSer = C.series(A, chartView, C.shiftAnchor(chartView, ui.anchor, -1));
  const label = view === 'day' ? C.fmtDate(Pd.from, { weekday: 'long', day: 'numeric', month: 'long' }) : view === 'week' ? `Semaine du ${C.fmtDate(Pd.from)} au ${C.fmtDate(Pd.to)}` : view === 'month' ? C.fmtDate(Pd.from, { month: 'long', year: 'numeric' }) : Pd.from.slice(0, 4);
  const pick = ui.pick != null ? ser[ui.pick] : null;
  const dd = view === 'day' ? C.dayDetail(A, Pd.from) : null;
  return h('div', {},
    h('h1', {}, 'Statistiques'),
    h('div', { class: 'seg', style: 'margin-top:10px' }, [['day', 'Jour'], ['week', 'Semaine'], ['month', 'Mois'], ['year', 'Année']].map(([k, l]) => h('button', { class: view === k ? 'on' : '', onclick: () => { ui.statsView = k; ui.pick = null; render(); } }, l))),
    h('div', { class: 'periodnav' }, h('button', { class: 'iconbtn', 'aria-label': 'Période précédente', onclick: () => { ui.anchor = C.shiftAnchor(view, ui.anchor, -1); ui.pick = null; render(); } }, icon('left')), h('b', {}, label), h('button', { class: 'iconbtn', 'aria-label': 'Période suivante', onclick: () => { ui.anchor = C.shiftAnchor(view, ui.anchor, 1); ui.pick = null; render(); } }, icon('chev'))),
    h('label', { class: 'chip' + (ui.compare ? ' on' : ''), style: 'cursor:pointer' }, h('input', { type: 'checkbox', checked: ui.compare, style: 'display:none', onchange: e => { ui.compare = e.target.checked; render(); } }), icon('arrows'), 'Comparer à la période précédente'),

    dd && h('div', {}, h('h2', {}, 'Détail de la journée'),
      h('div', { class: 'grid2' }, kpi('1 · Ventes / CA', eur(dd.revenue), delta(dd.revenue, prev.revenue), { big: true, dot: 'var(--blue)' }), kpi('2 · Dépenses', eur(dd.expenses), delta(dd.expenses, prev.expenses, true), { big: true, dot: 'var(--copper)' }),
        kpi('3 · Bénéfice', eur(dd.profit), delta(dd.profit, prev.profit), { big: true, dot: 'var(--violet)', cls: dd.profit < 0 ? 'bad' : '' }), kpi('4 · Solde disponible fin de journée', eur(dd.cashEnd), delta(dd.cashEnd, prev.closing.cash), { big: true, dot: 'var(--cyan)' })),
      h('div', { class: 'banner info' }, icon('info'), h('span', {}, `Solde de début ${eur(dd.cashStart)} + entrées espèces ${eur(dd.cashIn)} − sorties espèces ${eur(dd.cashOut)} = ${eur(dd.cashEnd)}. Le solde de fin de journée n’est pas le bénéfice du jour.`))),

    h('h2', {}, view === 'day' ? 'A · Semaine en contexte' : 'A · Chiffre d’affaires et bénéfice'),
    h('div', { class: 'card' }, barChart(ser, ui.compare ? prevSer : null, i => { ui.pick = ui.pick === i ? null : i; render(); }, view === 'day' ? ser.findIndex(b => b.from === ui.anchor) : ui.pick, chartView),
      h('div', { class: 'legend' }, h('span', {}, h('i', { class: 'dot', style: 'background:var(--blue)' }), 'CA'), h('span', {}, h('i', { class: 'dot', style: 'background:var(--copper)' }), 'Bénéfice'), ui.compare && h('span', {}, h('i', { class: 'dot', style: 'background:rgba(255,255,255,.25)' }), 'Période précédente')),
      pick && h('div', { class: 'tip' }, h('div', { class: 't' }, chartView === 'year' ? C.fmtDate(pick.from, { month: 'long', year: 'numeric' }) : C.fmtDate(pick.from, { weekday: 'long', day: 'numeric', month: 'long' })),
        kv('CA', eur(pick.revenue)), kv('Bénéfice', eur(pick.profit)), kv('Commandes livrées', String(pick.orders)), kv('Solde disponible en fin de période', eur(pick.cash)),
        h('button', { class: 'btn sm primary block', style: 'margin-top:8px', onclick: () => { ui.statsView = chartView === 'year' ? 'month' : 'day'; ui.anchor = pick.from; ui.pick = null; render(); window.scrollTo({ top: 0 }); } }, 'Ouvrir la période détaillée')),
      !pick && view !== 'day' && h('p', { class: 'faint', style: 'font-size:12px;margin:8px 0 0' }, 'Touchez une barre pour explorer le point, puis ouvrir la période détaillée.')),

    h('h2', {}, 'Synthèse financière'),
    h('div', { class: 'grid2' },
      kpi('Chiffre d’affaires', eur(cur.revenue), delta(cur.revenue, prev.revenue)), kpi('Dépenses', eur(cur.expenses), delta(cur.expenses, prev.expenses, true)),
      kpi('Bénéfice', eur(cur.profit), delta(cur.profit, prev.profit), { cls: cur.profit < 0 ? 'bad' : '' }), kpi('Solde disponible (fin)', eur(cur.closing.cash), delta(cur.closing.cash, prev.closing.cash)),
      kpi('Encaissements', eur(cur.netReceipts), delta(cur.netReceipts, prev.netReceipts)), kpi('Marge brute', eur(cur.margin), delta(cur.margin, prev.margin)),
      kpi('Taux de marque', C.fmtPct(cur.marginRate), 'marge / CA'), kpi('Taux de marge', C.fmtPct(cur.markupRate), 'marge / coût d’achat'),
      kpi('Panier moyen', eur(cur.avgBasket), delta(cur.avgBasket, prev.avgBasket)), kpi('Commandes livrées', String(cur.orders), delta(cur.orders, prev.orders)),
      C.showTotalTreasury(cur.closing) && kpi('Trésorerie totale', eur(cur.closing.total), 'espèces + comptes', { cls: '' })),
    cur.revenue !== cur.netReceipts && h('div', { class: 'banner info' }, icon('info'), h('span', {}, `CA ${eur(cur.revenue)} ≠ encaissements ${eur(cur.netReceipts)} : écart dû aux ventes à crédit, acomptes et règlements de périodes antérieures.`)),
    h('div', { class: 'card', style: 'margin-top:10px' }, kv('Coût d’achat des ventes', eur(cur.cogs)), kv('Charges', eur(cur.charges)), kv('Pertes de stock (casse, inventaire)', eur(cur.stockLoss)), kv('Retours clients', eur(cur.returnsAmount)), kv('Achats de stock reçus (≠ dépense)', eur(cur.purchasesReceived)), kv('Payé aux fournisseurs', eur(cur.supplierPaid))),

    h('h2', {}, 'Clients'),
    h('div', { class: 'grid2' },
      kpi('Commandes (clients identifiés)', String(cur.clients.orders), delta(cur.clients.orders, prev.clients.orders)), kpi('Clients distincts', String(cur.clients.distinct), delta(cur.clients.distinct, prev.clients.distinct)),
      kpi('Nouveaux clients', String(cur.clients.newCount), '1re commande livrée dans la période'), kpi('Clients récurrents', String(cur.clients.returningCount), 'déjà clients avant la période'),
      kpi('Fidèles (≥ 2 commandes)', String(cur.clients.loyalCount), 'dans la période'), kpi('Fréquence', cur.clients.frequency.toLocaleString('fr-FR', { maximumFractionDigits: 2 }), 'commandes / client'),
      kpi('Panier moyen / client', eur(cur.clients.avgPerClient), delta(cur.clients.avgPerClient, prev.clients.avgPerClient)), kpi('Ventes anonymes', String(cur.clients.anonymousOrders), eur(cur.clients.anonymousRevenue) + ' (hors stats clients)')),
    cur.clients.top.length > 0 && h('div', { class: 'card', style: 'margin-top:10px' }, cur.clients.top.slice(0, 5).map(x => h('button', { class: 'row', onclick: () => openClient(x.clientId) }, h('span', { class: 'mid' }, h('b', {}, clientName(x.clientId)), h('small', {}, `${x.orders} commande(s)`)), h('span', { class: 'right' }, h('b', { class: 'amt' }, eur(x.revenue)))))),

    h('h2', {}, 'B · Solde disponible en fin de ' + (chartView === 'year' ? 'mois' : 'jour')),
    h('div', { class: 'card' }, lineChart(ser)),
    h('h2', {}, 'C · Classement des produits'),
    h('div', { class: 'card' }, cur.products.length ? cur.products.map(x => { const max = cur.products[0].revenue || 1; return h('div', { class: 'rank' }, h('b', {}, P(x.productId)?.name), h('span', { class: 'num' }, `${eur(x.revenue)} · marge ${eur(x.margin)}`), h('div', { class: 'track' }, h('i', { style: `width:${Math.max(0, x.revenue) / max * 100}%` }), h('i', { class: 'm', style: `width:${Math.max(0, x.margin) / max * 100}%` }))); }) : h('div', { class: 'empty' }, 'Aucune vente dans la période.')),
    definitions());
}
function definitions() {
  const D = [['Chiffre d’affaires', 'Ventes livrées dans la période (fait générateur : la livraison), moins les retours.'], ['Encaissements', 'Argent réellement reçu, moins les remboursements. Une affectation d’acompte n’est pas un encaissement.'],
    ['Dépenses', 'Charges saisies + pertes de stock (casse, écarts d’inventaire) valorisées au coût moyen. Les achats de stock n’en font pas partie : ils deviennent un coût à la vente.'], ['Bénéfice', 'CA − coût d’achat des ventes − dépenses.'],
    ['Solde disponible', 'Espèces détenues à la date (ouverture + entrées − sorties en espèces).'], ['Trésorerie totale', 'Espèces + comptes. Affichée seulement si différente du solde disponible.'],
    ['Taux de marque / taux de marge', 'Marge ÷ CA, et marge ÷ coût d’achat. Les deux sont montrés pour éviter toute ambiguïté.'],
    ['Nouveau client', 'Client identifié dont la toute première commande livrée tombe dans la période.'], ['Client récurrent', 'Client identifié ayant commandé dans la période et déjà client avant son début.'],
    ['Clients anonymes', 'Comptés dans le CA et les commandes, exclus des indicateurs clients. Règlement intégral obligatoire.'], ['Doublons', 'Détectés à la création (téléphone ou nom normalisés) ; fusion des fiches depuis la fiche client.']];
  return h('details', { class: 'defs' }, h('summary', {}, 'Définitions utilisées'), h('dl', {}, D.map(([t, d]) => [h('dt', {}, t), h('dd', {}, d)])));
}
function barChart(ser, prevSer, onPick, sel, view) {
  const W = 340, H = 170, pad = 22, n = ser.length, bw = (W - pad) / n;
  const vals = ser.flatMap(b => [b.revenue, b.profit]).concat(prevSer ? prevSer.map(b => b.revenue) : []);
  const max = Math.max(1, ...vals), min = Math.min(0, ...vals), y = v => 8 + (H - 30) * (1 - (v - min) / (max - min || 1));
  const g = s('svg', { viewBox: `0 0 ${W} ${H}`, class: 'chart', role: 'img', 'aria-label': 'Graphique du chiffre d’affaires et du bénéfice' });
  g.append(s('defs', {}, s('linearGradient', { id: 'gA', x1: 0, y1: 0, x2: 0, y2: 1 }, s('stop', { offset: 0, 'stop-color': '#7aa2ff' }), s('stop', { offset: 1, 'stop-color': '#9a6cff' }))));
  [0, .5, 1].forEach(t => { const v = min + (max - min) * t; g.append(s('line', { x1: pad, x2: W, y1: y(v), y2: y(v), class: 'grid' }), s('text', { x: 0, y: y(v) + 3 }, v >= 100000 ? Math.round(v / 100000) + 'k' : Math.round(v / 100))); });
  const pts = [];
  ser.forEach((b, i) => {
    const x = pad + i * bw, w = Math.max(2, bw * .62), cx = x + bw / 2;
    if (prevSer && prevSer[i]) g.append(s('rect', { x: cx - w / 2 - 2, y: y(Math.max(0, prevSer[i].revenue)), width: w, height: Math.abs(y(prevSer[i].revenue) - y(0)), rx: 3, fill: 'rgba(255,255,255,.12)' }));
    g.append(s('rect', { x: cx - w / 2 + (prevSer ? 2 : 0), y: y(Math.max(0, b.revenue)), width: w, height: Math.abs(y(b.revenue) - y(0)), rx: 3, fill: 'url(#gA)', opacity: sel == null || sel === i ? 1 : .35 }));
    pts.push([cx, y(b.profit)]);
    const showLbl = n <= 12 || i % Math.ceil(n / 8) === 0;
    if (showLbl) g.append(s('text', { x: cx, y: H - 6, 'text-anchor': 'middle', fill: sel === i ? '#fff' : null }, view === 'year' ? C.fmtDate(b.from, { month: 'narrow' }) : view === 'week' ? C.fmtDate(b.from, { weekday: 'short' }).slice(0, 3) : String(+b.from.slice(8))));
  });
  g.append(s('polyline', { points: pts.map(p => p.join(',')).join(' '), fill: 'none', stroke: '#d99163', 'stroke-width': 2, 'stroke-linejoin': 'round' }));
  pts.forEach((p, i) => g.append(s('circle', { cx: p[0], cy: p[1], r: sel === i ? 4.5 : 2.5, fill: '#d99163' })));
  ser.forEach((b, i) => g.append(s('rect', { class: 'hit', x: pad + i * bw, y: 0, width: bw, height: H, onclick: () => onPick(i) }, s('title', {}, `${b.from} : CA ${eur(b.revenue)}, bénéfice ${eur(b.profit)}`))));
  g.append(s('line', { x1: pad, x2: W, y1: y(0), y2: y(0), stroke: 'rgba(255,255,255,.2)' }));
  return g;
}
function lineChart(ser) {
  const W = 340, H = 120, pad = 22, n = ser.length, vals = ser.map(b => b.cash);
  const max = Math.max(...vals, 1), min = Math.min(...vals, 0), x = i => pad + (W - pad - 6) * (n === 1 ? .5 : i / (n - 1)), y = v => 8 + (H - 26) * (1 - (v - min) / (max - min || 1));
  const pts = ser.map((b, i) => [x(i), y(b.cash)]);
  const g = s('svg', { viewBox: `0 0 ${W} ${H}`, class: 'chart', role: 'img', 'aria-label': 'Courbe du solde disponible' });
  g.append(s('defs', {}, s('linearGradient', { id: 'gB', x1: 0, y1: 0, x2: 0, y2: 1 }, s('stop', { offset: 0, 'stop-color': 'rgba(95,212,255,.35)' }), s('stop', { offset: 1, 'stop-color': 'rgba(95,212,255,0)' }))));
  [min, max].forEach(v => g.append(s('line', { x1: pad, x2: W, y1: y(v), y2: y(v), class: 'grid' }), s('text', { x: 0, y: y(v) + 3 }, Math.round(v / 100))));
  g.append(s('path', { d: `M${pts[0][0]},${y(min)} L${pts.map(p => p.join(',')).join(' L')} L${pts[n - 1][0]},${y(min)} Z`, fill: 'url(#gB)' }));
  g.append(s('polyline', { points: pts.map(p => p.join(',')).join(' '), fill: 'none', stroke: '#5fd4ff', 'stroke-width': 2 }));
  g.append(s('text', { x: W - 4, y: Math.max(12, pts[n - 1][1] - 6), 'text-anchor': 'end', fill: '#eef1f7' }, eur(vals[n - 1])));
  return g;
}

// ===== VUES DU MENU LATÉRAL =====
function clientsView() {
  const R = C.receivables(S), q = C.normName(ui.cq || '');
  const rows = liveClients().filter(c => !q || C.normName(c.name + ' ' + c.phone + ' ' + c.address).includes(q)).map(c => ({ c, due: C.clientReceivable(S, c.id), credit: C.clientCredit(S, c.id), n: S.orders.filter(o => !o.deleted && o.clientId === c.id).length })).sort((a, b) => b.due - a.due || b.n - a.n);
  return h('div', {},
    h('h1', {}, 'Clients & créances'), h('p', { class: 'sub' }, 'Montants encore dus à ce jour, hors factures entièrement réglées.'),
    h('div', { class: 'grid3' }, kpi('Facturé (livré)', eur(R.billed)), kpi('Réglé', eur(R.paid)), kpi('Net à recevoir', eur(R.net), null, { cls: 'warn' })),
    h('div', { class: 'card', style: 'margin-top:10px' }, kv('Restant dû sur commandes livrées', eur(R.due)), kv('Acomptes non affectés', '−' + eur(R.credits)), kv('Net à recevoir', eur(R.net), 'total'), kv(`Commandes en attente (${R.pendingCount})`, `${eur(R.pendingAmount)} dont ${eur(R.pendingPrepaid)} déjà réglés`)),
    h('div', { class: 'inrow', style: 'margin-top:14px' }, h('input', { class: 'input', type: 'search', placeholder: 'Rechercher', value: ui.cq || '', onchange: e => { ui.cq = e.target.value; render(); } }), h('button', { class: 'btn narrow', onclick: () => clientFormFlow() }, '+ Client')),
    h('div', { class: 'card', style: 'margin-top:10px' }, rows.length ? rows.map(({ c, due, credit, n }) => h('button', { class: 'row', onclick: () => openClient(c.id) }, h('span', { class: 'ico ' + (due ? 'unpaid' : 'paid') }, icon('users')),
      h('span', { class: 'mid' }, h('b', {}, c.name), h('small', {}, [c.phone, c.address].filter(Boolean).join(' · ') || '—'), h('small', { class: 'faint' }, `${n} commande(s)` + (credit ? ` · acompte ${eur(credit)}` : ''))),
      h('span', { class: 'right' }, h('b', { class: 'amt ' + (due ? 'warn' : '') }, due ? eur(due) : 'À jour')))) : h('div', { class: 'empty' }, 'Aucun client.')));
}
function clientFormFlow(c = null) {
  const st = c ? { name: c.name, phone: c.phone, address: c.address } : { name: '', phone: '', address: '' };
  const sh = sheet(c ? 'Modifier la fiche' : 'Nouveau client', () => {
    const dups = C.findDuplicates(S, st, c?.id);
    return h('div', {}, field('Nom', h('input', { class: 'input', value: st.name, oninput: e => (st.name = e.target.value), onchange: () => drawSheet(sh) })),
      field('Téléphone', h('input', { class: 'input', inputmode: 'tel', value: st.phone, oninput: e => (st.phone = e.target.value), onchange: () => drawSheet(sh) })),
      field('Adresse', h('input', { class: 'input', value: st.address, oninput: e => (st.address = e.target.value) })),
      dups.length > 0 && h('div', { class: 'banner' }, icon('info'), h('span', {}, 'Doublon possible : ' + dups.map(d => d.name).join(', ') + '. Vous pourrez fusionner les fiches depuis la fiche client.')),
      h('button', { class: 'btn primary block', onclick: () => { const r = c ? exec('updateClient', { id: c.id, ...st }, 'Fiche modifiée') : exec('addClient', st, 'Client créé'); if (r.ok) closeSheet(sh); } }, 'Enregistrer'));
  });
}
function openClient(id) {
  sheet(() => CL(id)?.name || 'Client', () => {
    const c = CL(id); if (!c) return null; if (c.mergedInto) return null;
    const orders = S.orders.filter(o => !o.deleted && o.clientId === id).sort((a, b) => b.seq - a.seq);
    const pays = S.payments.filter(p => p.clientId === id).sort((a, b) => b.seq - a.seq);
    const due = C.clientReceivable(S, id), credit = C.clientCredit(S, id), first = an().firstOrder.get(id);
    const ca = orders.filter(o => o.status === 'delivered').reduce((t, o) => t + C.orderBilled(S, o), 0);
    const dups = C.findDuplicates(S, c, id);
    return h('div', {},
      h('p', { class: 'muted', style: 'margin-top:0' }, [c.phone, c.address].filter(Boolean).join(' · ') || 'Aucune coordonnée'),
      h('div', { class: 'grid3' }, kpi('Reste dû', eur(due), null, { cls: due ? 'warn' : '' }), kpi('Acompte', eur(credit)), kpi('CA cumulé', eur(ca))),
      h('p', { class: 'faint', style: 'font-size:12px' }, `${orders.length} commande(s) · client depuis ${first ? C.fmtDate(first, { month: 'long', year: 'numeric' }) : '—'}`),
      h('div', { class: 'btns' }, h('button', { class: 'btn primary', onclick: () => payFlow(id) }, icon('cash'), 'Encaisser'),
        credit > 0 && h('button', { class: 'btn', onclick: async () => { const v = await ask({ title: 'Rembourser l’acompte', text: 'Sortie d’argent réelle vers le client.', ok: 'Rembourser', input: { label: 'Montant (€)', inputmode: 'decimal', value: (credit / 100).toFixed(2).replace('.', ',') } }); if (v !== false) exec('refundClient', { date: today(), clientId: id, amount: C.parseEUR(v), method: 'cash' }, 'Remboursement enregistré'); } }, 'Rembourser'),
        h('button', { class: 'btn', onclick: () => clientFormFlow(c) }, 'Modifier'),
        h('button', { class: 'btn', onclick: () => { ui.draft = { ...newDraft(), clientId: id, address: c.address }; ui.addMode = 'sale'; closeAllSheets(); go('add'); } }, '+ Commande')),
      dups.length > 0 && h('div', { class: 'banner', style: 'margin-top:12px' }, icon('users'), h('span', {}, 'Fiche(s) similaire(s) : ', dups.map(d => h('button', { style: 'text-decoration:underline;margin-right:8px', onclick: async () => { if (await ask({ title: `Fusionner « ${d.name} » dans « ${c.name} » ?`, text: 'Commandes et règlements sont rattachés à cette fiche. La fiche fusionnée disparaît des listes.', ok: 'Fusionner', danger: true })) exec('mergeClients', { keepId: id, dropId: d.id }, 'Fiches fusionnées'); } }, `fusionner ${d.name}`)))),
      h('h2', {}, 'Commandes'), h('div', { class: 'card' }, orders.length ? orders.slice(0, 30).map(orderRow) : h('div', { class: 'empty' }, 'Aucune commande.')),
      h('h2', {}, 'Règlements'), h('div', { class: 'card' }, pays.length ? pays.map(p => h('div', { class: 'row' + (p.cancelled ? ' struck' : '') }, h('span', { class: 'ico ' + (p.cancelled ? '' : 'paid') }, icon('cash')),
        h('span', { class: 'mid' }, h('b', {}, `${p.kind === 'refund' ? 'Remboursement' : 'Encaissement'} · ${C.fmtDate(p.date)}`), h('small', {}, C.METHODS[p.method] + (p.cancelled ? ` · annulé : ${p.cancelReason}` : p.kind === 'in' ? ` · non affecté ${eur(C.paymentFree(S, p))}` : ''))),
        h('span', { class: 'right' }, h('b', { class: 'amt' }, eur(p.amount)), !p.cancelled && h('button', { class: 'btn sm danger', onclick: async () => { const why = await ask({ title: 'Annuler ce règlement', text: 'Il reste visible, barré, avec son motif ; caisse, créances et acomptes sont recalculés.', danger: true, ok: 'Annuler', input: { label: 'Motif (obligatoire)' } }); if (why !== false) exec('cancelPayment', { id: p.id, reason: why }, 'Règlement annulé (tracé)'); } }, 'Annuler')))) : h('div', { class: 'empty' }, 'Aucun règlement.')));
  });
}
function suppliersView() {
  const F = C.payables(S);
  return h('div', {},
    h('h1', {}, 'Fournisseurs & dettes'), h('p', { class: 'sub' }, 'Impayé / partiel / réglé, sans échéances. La dette naît à la réception.'),
    h('div', { class: 'grid2' }, kpi('Dettes fournisseurs', eur(F.debt), `${F.unpaidRows} réassort(s) non soldé(s)`, { cls: 'warn', big: true }), kpi('Avances versées', eur(F.advance), 'payé avant réception')),
    h('div', { class: 'btns' }, h('button', { class: 'btn', onclick: async () => { const n = await ask({ title: 'Nouveau fournisseur', input: { label: 'Nom' }, ok: 'Créer' }); if (n) exec('addSupplier', { name: n }, 'Fournisseur créé'); } }, '+ Fournisseur')),
    h('div', { class: 'card', style: 'margin-top:10px' }, S.suppliers.length ? S.suppliers.map(f => { const v = C.supplierView(S, f.id); return h('button', { class: 'row', onclick: () => openSupplier(f.id) }, h('span', { class: 'ico ' + (v.debt ? 'unpaid' : 'paid') }, icon('truck')), h('span', { class: 'mid' }, h('b', {}, f.name), h('small', {}, `Reçu ${eur(v.received)} · payé ${eur(v.paid)}`)), h('span', { class: 'right' }, h('b', { class: 'amt' }, v.debt ? eur(v.debt) : v.advance ? 'Avance ' + eur(v.advance) : 'Soldé'))); }) : h('div', { class: 'empty' }, 'Aucun fournisseur.')));
}
function openSupplier(id) {
  sheet(() => supName(id), () => {
    const v = C.supplierView(S, id), pays = S.supplierPayments.filter(p => p.supplierId === id).sort((a, b) => b.seq - a.seq);
    return h('div', {},
      h('div', { class: 'grid3' }, kpi('Dette', eur(v.debt), null, { cls: v.debt ? 'warn' : '' }), kpi('Avance', eur(v.advance)), kpi('Commandé', eur(v.ordered))),
      h('div', { class: 'btns' }, h('button', { class: 'btn primary', onclick: async () => { const a = await ask({ title: 'Payer le fournisseur', text: 'Réparti automatiquement sur les réassorts les plus anciens.', ok: 'Payer', input: { label: 'Montant (€)', inputmode: 'decimal', value: v.debt ? (v.debt / 100).toFixed(2).replace('.', ',') : '' } }); if (a !== false) exec('addSupplierPayment', { date: today(), supplierId: id, amount: C.parseEUR(a), method: 'transfer' }, 'Paiement enregistré'); } }, 'Payer (virement)'),
        h('button', { class: 'btn', onclick: async () => { const a = await ask({ title: 'Payer en espèces', ok: 'Payer', input: { label: 'Montant (€)', inputmode: 'decimal' } }); if (a !== false) exec('addSupplierPayment', { date: today(), supplierId: id, amount: C.parseEUR(a), method: 'cash' }, 'Paiement enregistré'); } }, 'Payer (espèces)')),
      h('h2', {}, 'Achats de stock'), h('div', { class: 'card' }, v.rows.length ? v.rows.slice().reverse().map(r => h('div', { class: 'row' }, h('span', { class: 'ico ' + r.payState }, icon('box')),
        h('span', { class: 'mid' }, h('b', {}, `${P(r.productId)?.name} · ${C.fmtQty(r.qty, P(r.productId)?.unit)}`), h('small', {}, `${C.fmtDate(r.date)} · ${r.status === 'received' ? 'reçu le ' + C.fmtDate(r.receivedDate) : 'commandé, non reçu'}${r.payState === 'partial' ? ` · reste ${eur(r.left)}` : ''}`)),
        h('span', { class: 'right' }, h('b', { class: 'amt' }, eur(r.totalCost)), payBadge(r.payState), r.status === 'ordered' && h('button', { class: 'btn sm', onclick: async () => { if (await ask({ title: 'Supprimer ce réassort non reçu ?', text: 'Placé dans la corbeille.', danger: true, ok: 'Corbeille' })) exec('trashPurchase', { id: r.id }, 'Réassort placé dans la corbeille'); } }, 'Corbeille')))) : h('div', { class: 'empty' }, 'Aucun achat.')),
      h('h2', {}, 'Paiements'), h('div', { class: 'card' }, pays.length ? pays.map(p => h('div', { class: 'row' + (p.cancelled ? ' struck' : '') }, h('span', { class: 'mid' }, h('b', {}, `${C.fmtDate(p.date)} · ${C.METHODS[p.method]}`), h('small', {}, p.cancelled ? 'Annulé : ' + p.cancelReason : 'Paiement')),
        h('span', { class: 'right' }, h('b', { class: 'amt' }, eur(p.amount)), !p.cancelled && h('button', { class: 'btn sm danger', onclick: async () => { const why = await ask({ title: 'Annuler ce paiement', danger: true, ok: 'Annuler', input: { label: 'Motif (obligatoire)' } }); if (why !== false) exec('cancelSupplierPayment', { id: p.id, reason: why }, 'Paiement annulé (tracé)'); } }, 'Annuler')))) : h('div', { class: 'empty' }, 'Aucun paiement.')));
  });
}
function expensesView() {
  const list = S.expenses.filter(e => !e.deleted).sort((a, b) => (a.date < b.date ? 1 : -1));
  const m = today().slice(0, 7), month = list.filter(e => e.date.startsWith(m)).reduce((t, e) => t + e.amount, 0);
  return h('div', {}, h('h1', {}, 'Dépenses'), h('p', { class: 'sub' }, 'Charges hors achats de stock.'),
    h('div', { class: 'grid2' }, kpi('Ce mois', eur(month), null, { big: true }), kpi('Nombre', String(list.length))),
    h('div', { class: 'btns' }, h('button', { class: 'btn primary', onclick: () => { ui.addMode = 'expense'; go('add'); } }, '+ Dépense')),
    h('div', { class: 'card', style: 'margin-top:10px' }, list.length ? list.slice(0, 80).map(e => h('div', { class: 'row' }, h('span', { class: 'ico' }, icon('receipt')), h('span', { class: 'mid' }, h('b', {}, e.label), h('small', {}, `${C.fmtDate(e.date)} · ${e.category} · ${C.METHODS[e.method]}`)),
      h('span', { class: 'right' }, h('b', { class: 'amt' }, eur(e.amount)), h('button', { class: 'btn sm', onclick: async () => { if (await ask({ title: 'Mettre en corbeille ?', ok: 'Corbeille', danger: true })) exec('trashExpense', { id: e.id }, 'Dépense placée dans la corbeille'); } }, 'Corbeille')))) : h('div', { class: 'empty' }, 'Aucune dépense.')));
}
function treasuryView() {
  const M = an().M, b = C.balancesAt(S, today(), M);
  const KIND = { receipt: 'Encaissement client', refund: 'Remboursement client', supplier: 'Paiement fournisseur', expense: 'Dépense', transfer: 'Virement interne' };
  return h('div', {}, h('h1', {}, 'Trésorerie'), h('p', { class: 'sub' }, 'Soldes à date. Le stock n’est jamais ajouté à la trésorerie.'),
    h('div', { class: 'grid3' }, kpi('Espèces', eur(b.cash)), kpi('Comptes', eur(b.bank)), kpi('Total', eur(b.total))),
    h('div', { class: 'btns' }, h('button', { class: 'btn', onclick: () => transferFlow('cash', 'bank') }, 'Dépôt espèces → banque'), h('button', { class: 'btn', onclick: () => transferFlow('bank', 'cash') }, 'Retrait banque → espèces')),
    h('h2', {}, 'Derniers mouvements'),
    h('div', { class: 'card' }, M.slice(-60).reverse().map(m => h('div', { class: 'row' }, h('span', { class: 'mid' }, h('b', {}, KIND[m.kind]), h('small', {}, `${C.fmtDate(m.date)} · ${m.account === 'cash' ? 'Espèces' : 'Compte'}`)), h('span', { class: 'right' }, h('b', { class: 'amt ' + (m.amount < 0 ? 'bad' : 'ok') }, (m.amount > 0 ? '+' : '') + eur(m.amount)))))));
}
async function transferFlow(from, to) {
  const v = await ask({ title: from === 'cash' ? 'Dépôt d’espèces en banque' : 'Retrait d’espèces', text: 'Mouvement interne : la trésorerie totale ne change pas.', ok: 'Enregistrer', input: { label: 'Montant (€)', inputmode: 'decimal' } });
  if (v !== false) exec('addTransfer', { date: today(), from, to, amount: C.parseEUR(v) }, 'Virement interne enregistré');
}
function trashView() {
  const o = S.orders.filter(x => x.deleted), a = S.purchases.filter(x => x.deleted), e = S.expenses.filter(x => x.deleted);
  const restore = (cmd, id) => exec(cmd, { id }, 'Restauré');
  return h('div', {}, h('h1', {}, 'Corbeille'), h('p', { class: 'sub' }, 'Éléments exclus des calculs, restaurables. La restauration est refusée si elle rendait les données incohérentes.'),
    h('div', { class: 'card' }, !(o.length + a.length + e.length) ? h('div', { class: 'empty' }, 'La corbeille est vide.') : [
      o.map(x => h('div', { class: 'row' }, h('span', { class: 'mid' }, h('b', {}, 'Commande — ' + clientName(x.clientId)), h('small', {}, `${C.fmtDate(x.date)} · ${eur(C.lineTotal(x))}`)), h('span', { class: 'right' }, h('button', { class: 'btn sm', onclick: () => restore('restoreOrder', x.id) }, 'Restaurer'), h('button', { class: 'btn sm danger', onclick: async () => { if (await ask({ title: 'Supprimer définitivement ?', text: 'Action irréversible.', danger: true, ok: 'Supprimer' })) exec('purgeOrder', { id: x.id }, 'Supprimée définitivement'); } }, 'Purger')))),
      a.map(x => h('div', { class: 'row' }, h('span', { class: 'mid' }, h('b', {}, 'Réassort — ' + P(x.productId)?.name), h('small', {}, `${C.fmtDate(x.date)} · ${eur(x.totalCost)}`)), h('span', { class: 'right' }, h('button', { class: 'btn sm', onclick: () => restore('restorePurchase', x.id) }, 'Restaurer')))),
      e.map(x => h('div', { class: 'row' }, h('span', { class: 'mid' }, h('b', {}, 'Dépense — ' + x.label), h('small', {}, `${C.fmtDate(x.date)} · ${eur(x.amount)}`)), h('span', { class: 'right' }, h('button', { class: 'btn sm', onclick: () => restore('restoreExpense', x.id) }, 'Restaurer'))))]));
}
function backupView() {
  return h('div', {}, h('h1', {}, 'Sauvegarde & sécurité'),
    h('div', { class: 'card' }, kv('Stockage', 'Local, sur cet appareil'), kv('Chiffrement au repos', V.hasPin() ? 'AES-256-GCM · PBKDF2 600 000 it.' : 'Désactivé'), kv('Verrouillage auto', `${S.settings.autoLockMin} min d’inactivité`), kv('Réseau', 'Aucun (CSP connect-src none)')),
    h('div', { class: 'btns' }, h('button', { class: 'btn primary', onclick: exportFlow }, icon('download'), 'Exporter (chiffré)'), h('button', { class: 'btn', onclick: importFlow }, 'Restaurer un fichier')),
    !V.hasPin() && h('button', { class: 'btn block', style: 'margin-top:8px', onclick: setupPin }, icon('lock'), 'Créer un code PulseLock'),
    h('div', { class: 'banner info', style: 'margin-top:14px' }, icon('info'), h('span', {}, 'La sauvegarde est chiffrée par une phrase de passe distincte du code : conservez-la hors de l’appareil. Une sauvegarde régulière protège contre la perte ou le nettoyage du navigateur.')));
}
async function exportFlow() {
  const pass = await ask({ title: 'Phrase de passe de la sauvegarde', text: '10 caractères minimum. Sans elle, le fichier est illisible.', ok: 'Chiffrer et exporter', input: { label: 'Phrase de passe', type: 'password' } });
  if (pass === false) return; if (pass.length < 10) return toast('10 caractères minimum', 'bad');
  const blob = await V.exportBackup(S, pass), url = URL.createObjectURL(blob);
  const a = h('a', { href: url, download: `pulselock-${today()}.pulse.json` }); document.body.append(a); a.click(); a.remove(); setTimeout(() => URL.revokeObjectURL(url), 4000);
  toast('Sauvegarde chiffrée exportée', 'ok');
}
function importFlow() {
  const inp = h('input', { type: 'file', accept: '.json,application/json', onchange: async () => {
    const f = inp.files[0]; if (!f) return; const text = await f.text();
    const pass = await ask({ title: 'Déchiffrer la sauvegarde', ok: 'Déchiffrer', input: { label: 'Phrase de passe', type: 'password' } }); if (pass === false) return;
    try {
      const data = await V.importBackup(text, pass);
      if (!C.validateShape(data)) throw new Error('Structure de données non reconnue.');
      const errs = C.integrity(data); if (errs.length) throw new Error('Sauvegarde incohérente : ' + errs[0]);
      if (!(await ask({ title: 'Remplacer les données actuelles ?', text: `Sauvegarde valide : ${data.orders.length} commandes, ${data.clients.length} clients. Les données actuelles seront remplacées.`, danger: true, ok: 'Remplacer' }))) return;
      S = data; await V.save(S); closeAllSheets(); go('home'); toast('Sauvegarde restaurée', 'ok');
    } catch (e) { toast(e.message, 'bad'); }
  } }); inp.click();
}
function integrityView() {
  const A = an(), errs = C.integrity(S), t = today(), b = C.balancesAt(S, t, A.M), R = C.receivables(S);
  const checks = [
    ['Invariants métier (acomptes, règlements, stock, retours)', !errs.length, errs[0] || `${S.orders.length} commandes, ${S.payments.length} règlements vérifiés`],
    ['Trésorerie = ouverture + mouvements', b.total === S.settings.openingCash + S.settings.openingBank + A.M.filter(m => m.date <= t).reduce((x, m) => x + m.amount, 0), eur(b.total)],
    ['Net à recevoir = facturé − réglé − acomptes', R.net === R.billed - R.paid - R.credits, eur(R.net)],
    ['Valeur du stock = Σ quantité × coût moyen', sv().every(v => v.value === Math.round(Math.max(v.physical, 0) * v.cmp)), eur(sv().reduce((x, v) => x + v.value, 0))],
    ['Stock jamais ajouté à la trésorerie', true, 'règle de construction'],
    ['Affectations sans encaissement', S.allocations.every(a => S.payments.some(p => p.id === a.paymentId)), `${S.allocations.length} affectations`]
  ];
  return h('div', {}, h('h1', {}, 'Contrôle d’intégrité'), h('p', { class: 'sub' }, 'Vérifications recalculées à l’instant sur vos données. Chaque saisie est déjà refusée si elle viole un invariant.'),
    h('div', { class: 'card' }, checks.map(([l, ok, d]) => h('div', { class: 'row' }, h('span', { class: 'ico ' + (ok ? 'paid' : 'unpaid') }, icon(ok ? 'check' : 'x')), h('span', { class: 'mid' }, h('b', { style: 'white-space:normal' }, l), h('small', {}, d))))),
    h('h2', {}, 'Journal d’audit'), h('div', { class: 'card' }, S.audit.slice(-40).reverse().map(x => kv(new Date(x.at).toLocaleString('fr-FR', { dateStyle: 'short', timeStyle: 'short' }), x.action + (x.ref ? ' · ' + x.ref : '')))));
}
function aboutView() {
  return h('div', {}, h('h1', {}, 'À propos & limites'),
    h('div', { class: 'card' }, h('p', { style: 'margin-top:0' }, 'GS Compta PulseLock — prototype HTML Android (PWA hors ligne). Moteur métier testé automatiquement ; interface vérifiée par recette automatisée dans Chromium en gabarit Android.'),
      h('p', { class: 'muted' }, 'Limites connues : pas d’APK natif ; pas de recette sur un appareil Redmi physique ; chiffrement par WebCrypto natif non audité indépendamment ; un code court reste attaquable hors ligne si l’appareil est compromis — préférez 6 chiffres ou plus ; TVA non gérée (option à spécifier) ; données de démonstration fictives.')));
}
const VIEWS = { clients: clientsView, suppliers: suppliersView, expenses: expensesView, treasury: treasuryView, trash: trashView, backup: backupView, integrity: integrityView, about: aboutView };
const TABS = { home: homeTab, journal: journalTab, add: addTab, stocks: stocksTab, stats: statsTab };

// ---------- paramètres ----------
function settingsFlow() {
  const st = { openingDate: S.settings.openingDate, cash: (S.settings.openingCash / 100).toFixed(2).replace('.', ','), bank: (S.settings.openingBank / 100).toFixed(2).replace('.', ','), neg: S.settings.allowNegativeStock, lock: String(S.settings.autoLockMin) };
  const sh = sheet('Paramètres', () => h('div', {},
    field('Date d’ouverture', h('input', { class: 'input', type: 'date', value: st.openingDate, onchange: e => (st.openingDate = e.target.value) })),
    h('div', { class: 'inrow' }, field('Espèces à l’ouverture (€)', h('input', { class: 'input', inputmode: 'decimal', value: st.cash, oninput: e => (st.cash = e.target.value) })), field('Comptes à l’ouverture (€)', h('input', { class: 'input', inputmode: 'decimal', value: st.bank, oninput: e => (st.bank = e.target.value) }))),
    field('Verrouillage automatique (minutes)', h('input', { class: 'input', inputmode: 'numeric', value: st.lock, oninput: e => (st.lock = e.target.value) })),
    h('label', { class: 'check' }, h('input', { type: 'checkbox', checked: st.neg, onchange: e => (st.neg = e.target.checked) }), h('span', {}, 'Autoriser le stock négatif (déconseillé)')),
    h('button', { class: 'btn primary block', style: 'margin-top:12px', onclick: () => { const r = exec('setSettings', { openingDate: st.openingDate, openingCash: C.parseEUR(st.cash), openingBank: C.parseEUR(st.bank), allowNegativeStock: st.neg, autoLockMin: Math.max(1, parseInt(st.lock) || 3) }, 'Paramètres enregistrés'); if (r.ok) closeSheet(sh); } }, 'Enregistrer'),
    h('h2', {}, 'Code PulseLock'),
    h('div', { class: 'btns' }, h('button', { class: 'btn', onclick: setupPin }, V.hasPin() ? 'Changer le code' : 'Créer un code'),
      V.hasPin() && h('button', { class: 'btn danger', onclick: async () => { if (await ask({ title: 'Retirer le code ?', text: 'Les données seront stockées en clair sur l’appareil.', danger: true, ok: 'Retirer' })) { await V.removePin(S); render(); toast('Code retiré'); } } }, 'Retirer le code')),
    h('h2', {}, 'Données'),
    h('div', { class: 'btns' }, h('button', { class: 'btn', onclick: async () => { if (await ask({ title: 'Charger le jeu d’essai ?', text: 'Données fictives cohérentes sur 45 jours. Remplace les données actuelles.', danger: true, ok: 'Charger' })) { S = demoState(today()); await V.save(S); closeAllSheets(); go('home'); toast('Jeu d’essai chargé', 'ok'); } } }, 'Jeu d’essai'),
      h('button', { class: 'btn danger', onclick: async () => { const t = await ask({ title: 'Tout effacer ?', text: 'Toutes les données locales seront supprimées. Tapez EFFACER pour confirmer.', danger: true, ok: 'Effacer', input: { label: 'Confirmation' } }); if (t === 'EFFACER') { V.wipe(); location.reload(); } } }, 'Tout effacer'))));
}

// ---------- verrou ----------
const lockEl = document.getElementById('lock');
let lockPress = null;
document.addEventListener('keydown', e => {
  if (lockEl.classList.contains('hidden') || !lockPress || e.target.tagName === 'INPUT') return;
  if (/^\d$/.test(e.key)) lockPress(e.key); else if (e.key === 'Backspace') lockPress('⌫'); else if (e.key === 'Enter') lockPress('ok');
});
function lockScreen(mode) {
  // mode : 'unlock' | 'create' | 'welcome'
  let pin = '', first = null, msg = '';
  const draw = () => {
    if (mode === 'welcome') {
      lockEl.replaceChildren(h('div', { class: 'sphere main' }, icon('lock')), h('h1', {}, 'GS Compta PulseLock'), h('p', {}, 'Comptabilité de terrain, 100 % locale et chiffrée. Aucune donnée ne quitte cet appareil.'),
        h('div', { style: 'display:grid;gap:10px;width:min(320px,100%)' },
          h('button', { class: 'btn primary', onclick: () => { S = C.emptyState(); S.settings.openingDate = today(); mode = 'create'; draw(); } }, 'Commencer (données vierges)'),
          h('button', { class: 'btn', onclick: () => { S = demoState(today()); mode = 'create'; draw(); } }, 'Découvrir avec le jeu d’essai'),
          h('button', { class: 'btn', onclick: importFlowFromLock }, 'Restaurer une sauvegarde')));
      return;
    }
    const title = mode === 'unlock' ? 'Entrez votre code' : first == null ? 'Créez un code (6 à 8 chiffres)' : 'Confirmez le code';
    lockEl.replaceChildren(h('div', { class: 'sphere main' }, icon('lock')), h('h1', {}, title),
      h('p', {}, mode === 'unlock' ? 'Les données sont chiffrées sur cet appareil.' : 'Il chiffre vos données sur l’appareil. Il ne peut pas être récupéré : exportez des sauvegardes.'),
      h('div', { class: 'pins' }, Array.from({ length: Math.max(6, pin.length) }, (_, i) => h('i', { class: i < pin.length ? 'on' : '' }))),
      h('div', { class: 'lockmsg bad', role: 'alert' }, msg),
      h('div', { class: 'pad' }, ['1', '2', '3', '4', '5', '6', '7', '8', '9', mode === 'unlock' ? '' : 'Passer', '0', '⌫'].map(k => h('button', { 'aria-label': k === '⌫' ? 'Effacer' : k, style: k === 'Passer' ? 'font-size:13px' : '', disabled: k === '' || null, onclick: () => press(k) }, k))),
      h('button', { class: 'btn primary', style: 'margin-top:16px;min-width:200px', onclick: () => press('ok') }, mode === 'unlock' ? 'Déverrouiller' : 'Valider'));
  };
  const press = async k => {
    msg = '';
    if (k === '⌫') pin = pin.slice(0, -1);
    else if (k === 'Passer') { await V.save(S); return enter(); }
    else if (/^\d$/.test(k) && pin.length < 8) pin += k;
    else if (k === 'ok' && mode === 'unlock') {
      if (pin.length < 6) msg = '6 chiffres minimum.';
      else {
        lockEl.querySelector('.lockmsg').textContent = 'Déchiffrement…';
        try { S = await V.unlock(pin); return enter(); } catch (e) { msg = e.message; pin = ''; }
      }
    } else if (k === 'ok' && mode === 'create') {
      if (pin.length < 6) msg = '6 chiffres minimum.';
      else if (first == null) { first = pin; pin = ''; }
      else if (first !== pin) { msg = 'Les codes ne correspondent pas. Recommencez.'; first = null; pin = ''; }
      else { lockEl.replaceChildren(h('p', {}, 'Chiffrement en cours…')); await V.setPin(S, pin); return enter(); }
    }
    draw();
  };
  lockPress = press; lockEl.classList.remove('hidden'); draw();
}
async function importFlowFromLock() { S = C.emptyState(); enter(); importFlow(); }
function enter() { lockEl.classList.add('hidden'); lockEl.replaceChildren(); document.getElementById('app').classList.remove('hidden'); bump(); render(); }
async function setupPin() { closeAllSheets(); document.getElementById('app').classList.add('hidden'); lockScreen('create'); }
function lockNow() {
  if (!V.hasPin()) return setupPin();
  V.lock(); S = null; _AS = _SVS = null; closeAllSheets(); closeDrawer(); root.replaceChildren(); document.getElementById('app').classList.add('hidden'); lockScreen('unlock');
}
let idle = null; const bump = () => { clearTimeout(idle); if (S && V.hasPin()) idle = setTimeout(lockNow, (S.settings.autoLockMin || 3) * 60000); };
['pointerdown', 'keydown'].forEach(ev => document.addEventListener(ev, bump, { passive: true }));
let hiddenAt = 0; document.addEventListener('visibilitychange', () => { if (document.hidden) hiddenAt = Date.now(); else if (S && V.hasPin() && Date.now() - hiddenAt > (S.settings.autoLockMin || 3) * 60000) lockNow(); });

// ---------- tiroir & navigation ----------
const drawer = document.getElementById('drawer'), scrim = document.getElementById('scrim');
function openDrawer() { drawer.classList.add('on'); scrim.classList.add('on'); }
function closeDrawer() { drawer.classList.remove('on'); scrim.classList.remove('on'); }
const MENU = [['Gestion', [['clients', 'users', 'Clients & créances'], ['suppliers', 'truck', 'Fournisseurs & dettes'], ['expenses', 'receipt', 'Dépenses'], ['treasury', 'wallet', 'Trésorerie']]], ['Données', [['trash', 'trash', 'Corbeille'], ['backup', 'download', 'Sauvegarde & sécurité'], ['integrity', 'shield', 'Contrôle d’intégrité'], ['about', 'info', 'À propos & limites']]]];
add(drawer, [h('div', { class: 'brand', style: 'padding:0 12px 8px' }, h('b', {}, 'GS Compta ', h('span', {}, 'PulseLock')), h('small', {}, 'Rubriques complémentaires')),
  MENU.map(([t, items]) => [h('h3', {}, t), items.map(([v, ic, l]) => h('button', { class: 'item', 'data-view': v, onclick: () => goView(v) }, icon(ic), h('span', {}, l)))])]);
scrim.addEventListener('click', closeDrawer);
document.getElementById('btnMenu').append(icon('menu')); document.getElementById('btnMenu').addEventListener('click', openDrawer);
document.getElementById('btnSettings').append(icon('gear')); document.getElementById('btnSettings').addEventListener('click', settingsFlow);
document.getElementById('btnLock').append(icon('lock')); document.getElementById('btnLock').addEventListener('click', lockNow);
const NAV = [['home', 'home', 'Accueil'], ['journal', 'journal', 'Journal'], ['add', 'plus', 'Ajouter'], ['stocks', 'box', 'Stocks'], ['stats', 'chart', 'Stats']];
document.getElementById('nav').append(...NAV.map(([t, ic, l]) => h('button', { class: 'tab' + (t === 'add' ? ' add' : ''), 'data-tab': t, onclick: () => go(t), 'aria-label': l }, t === 'add' ? h('span', { class: 'orb' }, icon(ic)) : icon(ic), h('span', {}, l))));
window.addEventListener('keydown', e => { if (e.key === 'Escape' && sheets.length) closeSheet(sheets[sheets.length - 1]); });

// ---------- démarrage ----------
(async function boot() {
  const st = V.status();
  if (st === 'locked') lockScreen('unlock');
  else if (st === 'plain') { try { S = V.readPlain(); if (!C.validateShape(S)) throw 0; enter(); } catch { lockScreen('welcome'); } }
  else lockScreen('welcome');
  if ('serviceWorker' in navigator && isSecureContext) navigator.serviceWorker.register('./sw.js').catch(() => {});
  if (navigator.storage?.persist) navigator.storage.persist().catch(() => {});
})();
// Accès de recette (lecture seule) pour les tests automatisés.
window.__pulse = { get state() { return S; }, core: C };
