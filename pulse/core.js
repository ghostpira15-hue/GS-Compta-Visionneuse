// GS Compta PulseLock / Nova Pulse — moteur métier.
// Pur, sans DOM : exécuté tel quel dans le navigateur et dans les tests Node.
// Montants en CENTIMES entiers. Quantités en unité de base (g, mL ou unité).
// Dates au format AAAA-MM-JJ (comparables comme des chaînes).

export const SCHEMA = 1;
export const METHODS = { cash: 'Espèces', card: 'Carte', transfer: 'Virement' };
export const accountOf = m => (m === 'cash' ? 'cash' : 'bank');
const ACCOUNTS = ['cash', 'bank'];

export function emptyState() {
  return {
    schema: SCHEMA, seq: 0,
    settings: { name: 'GS Compta', openingDate: '2026-01-01', openingCash: 0, openingBank: 0, allowNegativeStock: false, lowStockDays: 7, autoLockMin: 3 },
    clients: [], products: [], suppliers: [], orders: [], payments: [], allocations: [],
    purchases: [], supplierPayments: [], expenses: [], adjustments: [], returns: [], transfers: [], audit: []
  };
}

// ---------- utilitaires ----------
const sum = (arr, f) => arr.reduce((t, x) => t + f(x), 0);
const isDate = d => typeof d === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(d);
const cents = v => Number.isInteger(v);
export function fail(msg) { const e = new Error(msg); e.business = true; throw e; }
function need(cond, msg) { if (!cond) fail(msg); }
const nid = (s, p) => p + (++s.seq);
const byId = (arr, id) => arr.find(x => x.id === id);
export const normPhone = p => String(p || '').replace(/\D/g, '').replace(/^33/, '0');
export const normName = n => String(n || '').normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase().replace(/\s+/g, ' ').trim();
export const lineTotal = o => sum(o.lines, l => l.price);

export function addDays(d, n) { const t = new Date(d + 'T12:00:00Z'); t.setUTCDate(t.getUTCDate() + n); return t.toISOString().slice(0, 10); }
export function dayOfWeek(d) { return (new Date(d + 'T12:00:00Z').getUTCDay() + 6) % 7; } // lundi = 0

// ---------- commandes (toutes passent par run) ----------
const commands = {
  setSettings(s, a) {
    const o = { ...s.settings, ...a };
    need(isDate(o.openingDate), 'Date d’ouverture invalide.');
    need(cents(o.openingCash) && cents(o.openingBank), 'Soldes d’ouverture invalides.');
    s.settings = o;
  },

  addClient(s, { name, phone = '', address = '' }) {
    need(String(name || '').trim(), 'Nom du client obligatoire.');
    const id = nid(s, 'c');
    s.clients.push({ id, seq: s.seq, name: name.trim(), phone: phone.trim(), address: address.trim(), mergedInto: null });
    return id;
  },
  updateClient(s, { id, ...patch }) {
    const c = byId(s.clients, id); need(c && !c.mergedInto, 'Client introuvable.');
    if ('name' in patch) need(String(patch.name).trim(), 'Nom du client obligatoire.');
    Object.assign(c, patch);
  },
  // Dédoublonnage : toutes les pièces du client « drop » passent au client « keep ».
  mergeClients(s, { keepId, dropId }) {
    need(keepId !== dropId, 'Choisir deux fiches différentes.');
    const keep = byId(s.clients, keepId), drop = byId(s.clients, dropId);
    need(keep && drop && !keep.mergedInto && !drop.mergedInto, 'Fiches introuvables.');
    for (const o of s.orders) if (o.clientId === dropId) o.clientId = keepId;
    for (const p of s.payments) if (p.clientId === dropId) p.clientId = keepId;
    if (!keep.phone && drop.phone) keep.phone = drop.phone;
    if (!keep.address && drop.address) keep.address = drop.address;
    drop.mergedInto = keepId;
  },

  addProduct(s, { name, category = '', unit = 'g', presets = [], lowStock = 0 }) {
    need(String(name || '').trim(), 'Nom du produit obligatoire.');
    need(['g', 'mL', 'u'].includes(unit), 'Unité invalide.');
    for (const p of presets) need(p.qty > 0 && cents(p.price) && p.price >= 0, 'Suggestion de prix invalide.');
    const id = nid(s, 'p');
    s.products.push({ id, seq: s.seq, name: name.trim(), category: category.trim(), unit, presets, lowStock, archived: false });
    return id;
  },
  updateProduct(s, { id, ...patch }) {
    const p = byId(s.products, id); need(p, 'Produit introuvable.');
    if ('unit' in patch && patch.unit !== p.unit) need(!productUsed(s, id), 'Unité non modifiable : le produit a déjà des mouvements.');
    Object.assign(p, patch);
  },

  addSupplier(s, { name, phone = '' }) {
    need(String(name || '').trim(), 'Nom du fournisseur obligatoire.');
    const id = nid(s, 'f');
    s.suppliers.push({ id, seq: s.seq, name: name.trim(), phone });
    return id;
  },

  // Vente. status : 'pending' (sortie prévue) ou 'delivered' (sortie physique).
  // pay : { amount, method } règlement immédiat (total ou partiel). useCredit : acompte existant à affecter (confirmé par l’utilisateur).
  addOrder(s, { date, clientId = null, address = '', lines, status = 'pending', pay = null, useCredit = 0, note = '' }) {
    need(isDate(date), 'Date invalide.');
    need(['pending', 'delivered'].includes(status), 'Statut invalide.');
    if (clientId) need(liveClient(s, clientId), 'Client introuvable.');
    checkLines(s, lines);
    const id = nid(s, 'o');
    const o = { id, seq: s.seq, date, clientId, address: address.trim(), lines: lines.map(l => ({ productId: l.productId, qty: +l.qty, price: l.price })), status, deliveredDate: null, deliveredSeq: null, deleted: false, note };
    if (status === 'delivered') { o.deliveredDate = date; o.deliveredSeq = s.seq; }
    s.orders.push(o);
    if (useCredit > 0) { need(clientId, 'Un acompte ne peut être affecté qu’à un client identifié.'); commands.allocateCredit(s, { clientId, orderId: id, amount: useCredit, date }); }
    if (pay && pay.amount > 0) commands.addPayment(s, { date, clientId, amount: pay.amount, method: pay.method, allocations: [{ orderId: id, amount: pay.amount }] });
    if (!clientId) need(orderDue(s, o) === 0, 'Vente anonyme : règlement intégral obligatoire (créance non rattachable).');
    return id;
  },
  updateOrder(s, { id, ...patch }) {
    const o = byId(s.orders, id); need(o && !o.deleted, 'Commande introuvable.');
    if ('clientId' in patch && patch.clientId !== o.clientId)
      need(!s.allocations.some(a => a.orderId === id && !a.cancelled), 'Changer de client impose d’abord d’annuler les règlements affectés.');
    if (patch.lines) { checkLines(s, patch.lines); patch.lines = patch.lines.map(l => ({ productId: l.productId, qty: +l.qty, price: l.price })); }
    if (patch.date) need(isDate(patch.date), 'Date invalide.');
    if (s.returns.some(r => r.orderId === id && !r.deleted) && patch.lines) fail('Commande avec retour : modifier les lignes est bloqué (traçabilité).');
    Object.assign(o, patch);
    if (o.status === 'delivered' && patch.date && o.deliveredDate < o.date) o.deliveredDate = o.date;
  },
  deliverOrder(s, { id, date }) {
    const o = byId(s.orders, id); need(o && !o.deleted, 'Commande introuvable.');
    need(o.status === 'pending', 'Commande déjà livrée.');
    need(isDate(date) && date >= o.date, 'La livraison ne peut précéder la commande.');
    o.status = 'delivered'; o.deliveredDate = date; o.deliveredSeq = ++s.seq;
  },
  undeliverOrder(s, { id }) {
    const o = byId(s.orders, id); need(o && o.status === 'delivered', 'Commande non livrée.');
    need(!s.returns.some(r => r.orderId === id && !r.deleted), 'Annulez d’abord les retours de cette commande.');
    o.status = 'pending'; o.deliveredDate = null; o.deliveredSeq = null;
  },
  trashOrder(s, { id }) {
    const o = byId(s.orders, id); need(o && !o.deleted, 'Commande introuvable.');
    o.deleted = true; o.deletedSeq = ++s.seq;
  },
  restoreOrder(s, { id }) {
    const o = byId(s.orders, id); need(o && o.deleted, 'Élément absent de la corbeille.');
    o.deleted = false; // l’intégrité (acomptes, stock) est revérifiée par run()
  },
  purgeOrder(s, { id }) {
    const o = byId(s.orders, id); need(o && o.deleted, 'Seuls les éléments de la corbeille peuvent être purgés.');
    s.orders = s.orders.filter(x => x !== o);
    s.allocations = s.allocations.filter(a => a.orderId !== id);
    s.returns = s.returns.filter(r => r.orderId !== id);
  },

  // Encaissement réel (entrée d’argent). Les affectations éventuelles ne créent aucun encaissement supplémentaire.
  addPayment(s, { date, clientId, amount, method = 'cash', allocations = [] }) {
    need(isDate(date), 'Date invalide.');
    need(cents(amount) && amount > 0, 'Montant invalide.');
    need(METHODS[method], 'Mode de règlement invalide.');
    if (clientId) need(liveClient(s, clientId), 'Client introuvable.');
    const id = nid(s, 'r');
    s.payments.push({ id, seq: s.seq, date, clientId, amount, method, kind: 'in', cancelled: false });
    for (const a of allocations) addAlloc(s, { paymentId: id, orderId: a.orderId, amount: a.amount, date });
    return id;
  },
  // Utilise un acompte non affecté (FIFO). Aucun mouvement de trésorerie.
  allocateCredit(s, { clientId, orderId, amount, date }) {
    need(cents(amount) && amount > 0, 'Montant invalide.');
    const o = byId(s.orders, orderId); need(o && !o.deleted && o.clientId === clientId, 'Commande non rattachée à ce client.');
    need(amount <= clientCredit(s, clientId), 'Acompte disponible insuffisant.');
    need(amount <= orderDue(s, o), 'Le montant dépasse le reste à régler de la commande.');
    let left = amount;
    for (const p of s.payments.filter(p => p.clientId === clientId && p.kind === 'in' && !p.cancelled).sort(chrono)) {
      const free = paymentFree(s, p); if (free <= 0) continue;
      const take = Math.min(free, left);
      addAlloc(s, { paymentId: p.id, orderId, amount: take, date: date || o.date });
      left -= take; if (!left) break;
    }
    need(left === 0, 'Acompte disponible insuffisant.');
  },
  cancelAllocation(s, { id, reason = '' }) {
    const a = byId(s.allocations, id); need(a && !a.cancelled, 'Affectation introuvable.');
    a.cancelled = true; a.cancelReason = reason; a.cancelSeq = ++s.seq;
  },
  // Annulation traçable : le règlement reste visible, barré, avec motif.
  cancelPayment(s, { id, reason }) {
    const p = byId(s.payments, id); need(p && !p.cancelled, 'Règlement introuvable ou déjà annulé.');
    need(String(reason || '').trim(), 'Motif d’annulation obligatoire.');
    p.cancelled = true; p.cancelReason = reason.trim(); p.cancelSeq = ++s.seq;
    for (const a of s.allocations) if (a.paymentId === id && !a.cancelled) { a.cancelled = true; a.cancelReason = 'Règlement annulé'; a.cancelSeq = s.seq; }
  },
  refundClient(s, { date, clientId, amount, method = 'cash' }) {
    need(isDate(date) && cents(amount) && amount > 0, 'Remboursement invalide.');
    need(clientId && liveClient(s, clientId), 'Client introuvable.');
    need(amount <= clientCredit(s, clientId), 'Le remboursement dépasse l’acompte disponible.');
    const id = nid(s, 'r');
    s.payments.push({ id, seq: s.seq, date, clientId, amount, method, kind: 'refund', cancelled: false });
    return id;
  },
  // Retour client : réduit le CA et le montant facturé ; remise en stock au coût de sortie si restock.
  addReturn(s, { date, orderId, productId, qty, amount, restock = true }) {
    const o = byId(s.orders, orderId); need(o && !o.deleted && o.status === 'delivered', 'Retour possible uniquement sur une commande livrée.');
    need(isDate(date) && date >= o.deliveredDate, 'Date de retour invalide.');
    need(qty > 0 && cents(amount) && amount >= 0, 'Quantité ou montant invalide.');
    const sold = sum(o.lines.filter(l => l.productId === productId), l => l.qty);
    const back = sum(s.returns.filter(r => r.orderId === orderId && r.productId === productId && !r.deleted), r => r.qty);
    need(qty <= sold - back + 1e-9, 'Quantité retournée supérieure à la quantité livrée.');
    const id = nid(s, 'x');
    s.returns.push({ id, seq: s.seq, date, orderId, productId, qty, amount, restock, deleted: false });
    // Si le client avait déjà payé plus que le nouveau montant facturé : l’excédent redevient un acompte.
    let excess = orderPaid(s, o) - orderBilled(s, o);
    for (const a of s.allocations.filter(a => a.orderId === orderId && !a.cancelled).sort((x, y) => y.seq - x.seq)) {
      if (excess <= 0) break;
      const cut = Math.min(a.amount, excess);
      a.amount -= cut; excess -= cut;
      if (!a.amount) { a.cancelled = true; a.cancelReason = 'Retour client'; }
    }
    return id;
  },

  addPurchase(s, { date, supplierId, productId, qty, totalCost, status = 'ordered' }) {
    need(isDate(date), 'Date invalide.');
    need(byId(s.suppliers, supplierId), 'Fournisseur introuvable.');
    need(byId(s.products, productId), 'Produit introuvable.');
    need(qty > 0 && cents(totalCost) && totalCost >= 0, 'Quantité ou coût invalide.');
    const id = nid(s, 'a');
    const p = { id, seq: s.seq, date, supplierId, productId, qty, totalCost, status: 'ordered', receivedDate: null, receivedSeq: null, deleted: false };
    s.purchases.push(p);
    if (status === 'received') { p.status = 'received'; p.receivedDate = date; p.receivedSeq = s.seq; }
    return id;
  },
  receivePurchase(s, { id, date }) {
    const p = byId(s.purchases, id); need(p && !p.deleted && p.status === 'ordered', 'Réassort introuvable ou déjà reçu.');
    need(isDate(date) && date >= p.date, 'La réception ne peut précéder la commande.');
    p.status = 'received'; p.receivedDate = date; p.receivedSeq = ++s.seq;
  },
  trashPurchase(s, { id }) { const p = byId(s.purchases, id); need(p && !p.deleted, 'Réassort introuvable.'); p.deleted = true; },
  restorePurchase(s, { id }) { const p = byId(s.purchases, id); need(p && p.deleted, 'Absent de la corbeille.'); p.deleted = false; },
  addSupplierPayment(s, { date, supplierId, amount, method = 'cash' }) {
    need(isDate(date) && cents(amount) && amount > 0, 'Paiement invalide.');
    need(byId(s.suppliers, supplierId) && METHODS[method], 'Fournisseur ou mode invalide.');
    const id = nid(s, 'v');
    s.supplierPayments.push({ id, seq: s.seq, date, supplierId, amount, method, cancelled: false });
    return id;
  },
  cancelSupplierPayment(s, { id, reason }) {
    const p = byId(s.supplierPayments, id); need(p && !p.cancelled, 'Paiement introuvable.');
    need(String(reason || '').trim(), 'Motif d’annulation obligatoire.');
    p.cancelled = true; p.cancelReason = reason.trim();
  },

  addExpense(s, { date, label, category = 'Divers', amount, method = 'cash' }) {
    need(isDate(date) && String(label || '').trim(), 'Libellé et date obligatoires.');
    need(cents(amount) && amount > 0 && METHODS[method], 'Montant ou mode invalide.');
    const id = nid(s, 'd');
    s.expenses.push({ id, seq: s.seq, date, label: label.trim(), category, amount, method, deleted: false });
    return id;
  },
  trashExpense(s, { id }) { const e = byId(s.expenses, id); need(e && !e.deleted, 'Dépense introuvable.'); e.deleted = true; },
  restoreExpense(s, { id }) { const e = byId(s.expenses, id); need(e && e.deleted, 'Absente de la corbeille.'); e.deleted = false; },

  // Ajustement : inventaire, casse, perte, stock initial. Valorisé au CMP (ou au coût fourni pour un stock initial).
  addAdjustment(s, { date, productId, qty, reason = 'inventaire', unitCost = null, note = '' }) {
    need(isDate(date) && byId(s.products, productId), 'Produit ou date invalide.');
    need(qty !== 0 && Number.isFinite(qty), 'Quantité invalide.');
    if (reason === 'initial') need(qty > 0 && unitCost != null && unitCost >= 0, 'Stock initial : quantité positive et coût unitaire requis.');
    const id = nid(s, 'j');
    s.adjustments.push({ id, seq: s.seq, date, productId, qty, reason, unitCost, note });
    return id;
  },
  addTransfer(s, { date, from, to, amount }) {
    need(isDate(date) && ACCOUNTS.includes(from) && ACCOUNTS.includes(to) && from !== to, 'Virement interne invalide.');
    need(cents(amount) && amount > 0, 'Montant invalide.');
    const id = nid(s, 't');
    s.transfers.push({ id, seq: s.seq, date, from, to, amount });
    return id;
  }
};

function liveClient(s, id) { const c = byId(s.clients, id); return c && !c.mergedInto; }
function productUsed(s, id) {
  return s.orders.some(o => o.lines.some(l => l.productId === id)) || s.purchases.some(p => p.productId === id) || s.adjustments.some(a => a.productId === id);
}
function checkLines(s, lines) {
  need(Array.isArray(lines) && lines.length, 'Au moins un produit est requis.');
  for (const l of lines) {
    need(byId(s.products, l.productId), 'Produit introuvable.');
    need(Number(l.qty) > 0, 'Quantité invalide.');
    need(cents(l.price) && l.price >= 0, 'Prix de vente invalide.');
  }
}
function addAlloc(s, { paymentId, orderId, amount, date }) {
  need(cents(amount) && amount > 0, 'Affectation invalide.');
  const p = byId(s.payments, paymentId), o = byId(s.orders, orderId);
  need(p && o && !o.deleted, 'Affectation impossible.');
  need((p.clientId || null) === (o.clientId || null), 'Règlement et commande de clients différents.');
  s.allocations.push({ id: nid(s, 'k'), seq: s.seq, date, paymentId, orderId, amount, cancelled: false });
}
const chrono = (a, b) => (a.date < b.date ? -1 : a.date > b.date ? 1 : a.seq - b.seq);

// ---------- lectures de base ----------
function activeAllocs(s) {
  const paid = new Set(s.payments.filter(p => !p.cancelled).map(p => p.id));
  const live = new Set(s.orders.filter(o => !o.deleted).map(o => o.id));
  return s.allocations.filter(a => !a.cancelled && paid.has(a.paymentId) && live.has(a.orderId));
}
export function orderBilled(s, o) { return lineTotal(o) - sum(s.returns.filter(r => r.orderId === o.id && !r.deleted), r => r.amount); }
export function orderPaid(s, o) { return sum(activeAllocs(s).filter(a => a.orderId === o.id), a => a.amount); }
export function orderDue(s, o) { return orderBilled(s, o) - orderPaid(s, o); }
export function orderPayState(s, o) { const due = orderDue(s, o), paid = orderPaid(s, o); return due <= 0 ? 'paid' : paid > 0 ? 'partial' : 'unpaid'; }
export function paymentFree(s, p) { return p.amount - sum(activeAllocs(s).filter(a => a.paymentId === p.id), a => a.amount); }
export function clientCredit(s, clientId) {
  const ps = s.payments.filter(p => p.clientId === clientId && !p.cancelled);
  const ins = ps.filter(p => p.kind === 'in');
  const allocated = sum(activeAllocs(s).filter(a => ins.some(p => p.id === a.paymentId)), a => a.amount);
  return sum(ins, p => p.amount) - allocated - sum(ps.filter(p => p.kind === 'refund'), p => p.amount);
}
export function clientReceivable(s, clientId) {
  return sum(s.orders.filter(o => !o.deleted && o.status === 'delivered' && o.clientId === clientId), o => Math.max(0, orderDue(s, o)));
}
export function receivables(s) {
  const delivered = s.orders.filter(o => !o.deleted && o.status === 'delivered');
  const billed = sum(delivered, o => orderBilled(s, o));
  const paid = sum(delivered, o => orderPaid(s, o));
  const credits = sum(s.clients.filter(c => !c.mergedInto), c => clientCredit(s, c.id));
  const pending = s.orders.filter(o => !o.deleted && o.status === 'pending');
  return { billed, paid, due: billed - paid, credits, net: billed - paid - credits, pendingCount: pending.length, pendingAmount: sum(pending, o => orderBilled(s, o)), pendingPrepaid: sum(pending, o => orderPaid(s, o)) };
}

export function supplierView(s, supplierId) {
  const purchases = s.purchases.filter(p => p.supplierId === supplierId && !p.deleted).sort(chrono);
  const pays = s.supplierPayments.filter(p => p.supplierId === supplierId && !p.cancelled);
  let pool = sum(pays, p => p.amount);
  const rows = purchases.map(p => {
    const take = Math.min(pool, p.totalCost); pool -= take;
    return { ...p, paid: take, left: p.totalCost - take, payState: take >= p.totalCost ? 'paid' : take > 0 ? 'partial' : 'unpaid' };
  });
  const received = sum(purchases.filter(p => p.status === 'received'), p => p.totalCost);
  const paid = sum(pays, p => p.amount);
  return { rows, received, ordered: sum(purchases.filter(p => p.status === 'ordered'), p => p.totalCost), paid, debt: Math.max(0, received - paid), advance: Math.max(0, paid - received) };
}
export function payables(s) {
  const v = s.suppliers.map(f => supplierView(s, f.id));
  return { debt: sum(v, x => x.debt), advance: sum(v, x => x.advance), unpaidRows: v.flatMap(x => x.rows).filter(r => r.status === 'received' && r.payState !== 'paid').length };
}

// ---------- stock : rejeu chronologique au coût moyen pondéré ----------
export function stockLedger(s) {
  const st = new Map(s.products.map(p => [p.id, { qty: 0, cmp: 0, minQty: 0, minDate: null }]));
  const ev = [];
  for (const p of s.purchases) if (!p.deleted && p.status === 'received') ev.push({ date: p.receivedDate, seq: p.receivedSeq, type: 'in', productId: p.productId, qty: p.qty, unit: p.qty ? p.totalCost / p.qty : 0, ref: p.id });
  for (const o of s.orders) if (!o.deleted && o.status === 'delivered') o.lines.forEach((l, i) => ev.push({ date: o.deliveredDate, seq: o.deliveredSeq + i / 100, type: 'out', productId: l.productId, qty: l.qty, ref: o.id }));
  const live = new Set(s.orders.filter(o => !o.deleted && o.status === 'delivered').map(o => o.id));
  for (const r of s.returns) if (!r.deleted && live.has(r.orderId)) ev.push({ date: r.date, seq: r.seq, type: 'ret', productId: r.productId, qty: r.qty, restock: r.restock, ref: r.id, orderId: r.orderId });
  for (const a of s.adjustments) ev.push({ date: a.date, seq: a.seq, type: a.reason === 'initial' ? 'init' : 'adj', productId: a.productId, qty: a.qty, unit: a.unitCost, ref: a.id });
  ev.sort(chrono);
  const outUnit = new Map(); // `${orderId}|${productId}` → coût unitaire de sortie
  for (const e of ev) {
    const x = st.get(e.productId); if (!x) continue;
    const incoming = (q, unit) => { const base = Math.max(x.qty, 0); const nq = base + q; x.cmp = nq > 0 ? (base * x.cmp + q * unit) / nq : unit; x.qty += q; };
    if (e.type === 'in' || e.type === 'init') { incoming(e.qty, e.unit); e.cost = e.qty * e.unit; }
    else if (e.type === 'out') {
      e.cost = e.qty * x.cmp; x.qty -= e.qty;
      const k = e.ref + '|' + e.productId, prev = outUnit.get(k);
      outUnit.set(k, prev ? { q: prev.q + e.qty, c: prev.c + e.cost } : { q: e.qty, c: e.cost });
    } else if (e.type === 'ret') {
      const k = outUnit.get(e.orderId + '|' + e.productId); const unit = k ? k.c / k.q : x.cmp;
      e.cost = e.qty * unit; // coût des ventes annulé
      if (e.restock) incoming(e.qty, unit); else e.lost = e.cost; // retour non remis en stock = perte
    } else if (e.type === 'adj') {
      e.cost = e.qty * (e.qty > 0 && e.unit != null ? e.unit : x.cmp);
      if (e.qty > 0) incoming(e.qty, e.unit != null ? e.unit : x.cmp); else x.qty += e.qty;
    }
    if (x.qty < x.minQty - 1e-9) { x.minQty = x.qty; x.minDate = e.date; }
  }
  return { products: st, events: ev };
}

export function stockView(s, L = stockLedger(s)) {
  return s.products.map(p => {
    const x = L.products.get(p.id);
    const pendingOut = sum(s.orders.filter(o => !o.deleted && o.status === 'pending').flatMap(o => o.lines).filter(l => l.productId === p.id), l => l.qty);
    const incoming = sum(s.purchases.filter(a => !a.deleted && a.status === 'ordered' && a.productId === p.id), a => a.qty);
    const soldLines = s.orders.filter(o => !o.deleted && o.status === 'delivered').flatMap(o => o.lines.filter(l => l.productId === p.id));
    const rets = s.returns.filter(r => !r.deleted && r.productId === p.id && s.orders.some(o => o.id === r.orderId && !o.deleted));
    const soldQty = sum(soldLines, l => l.qty) - sum(rets, r => r.qty);
    const revenue = sum(soldLines, l => l.price) - sum(rets, r => r.amount);
    const avgPrice = soldQty > 0 ? revenue / soldQty : 0; // prix de vente moyen pondéré (ventes réelles)
    const physical = round3(x.qty);
    const reserved = round3(pendingOut);
    return {
      product: p, physical, pendingOut: reserved, reserved, available: round3(physical - reserved), incoming: round3(incoming),
      forecast: round3(physical - reserved + incoming), cmp: x.cmp, value: Math.round(Math.max(physical, 0) * x.cmp),
      avgPrice, soldQty: round3(soldQty), revenue, unitMargin: avgPrice ? avgPrice - x.cmp : 0,
      markupRate: avgPrice && x.cmp ? (avgPrice - x.cmp) / x.cmp : null, marginRate: avgPrice ? (avgPrice - x.cmp) / avgPrice : null,
      low: p.lowStock > 0 && physical - reserved <= p.lowStock
    };
  });
}
const round3 = n => Math.round(n * 1000) / 1000;

// ---------- trésorerie ----------
export function cashMovements(s) {
  const m = [];
  for (const p of s.payments) if (!p.cancelled) m.push({ date: p.date, seq: p.seq, account: accountOf(p.method), amount: p.kind === 'refund' ? -p.amount : p.amount, kind: p.kind === 'refund' ? 'refund' : 'receipt', ref: p.id });
  for (const p of s.supplierPayments) if (!p.cancelled) m.push({ date: p.date, seq: p.seq, account: accountOf(p.method), amount: -p.amount, kind: 'supplier', ref: p.id });
  for (const e of s.expenses) if (!e.deleted) m.push({ date: e.date, seq: e.seq, account: accountOf(e.method), amount: -e.amount, kind: 'expense', ref: e.id });
  for (const t of s.transfers) { m.push({ date: t.date, seq: t.seq, account: t.from, amount: -t.amount, kind: 'transfer', ref: t.id }); m.push({ date: t.date, seq: t.seq, account: t.to, amount: t.amount, kind: 'transfer', ref: t.id }); }
  return m.sort(chrono);
}
export function balancesAt(s, date, M = cashMovements(s)) {
  const b = { cash: s.settings.openingCash, bank: s.settings.openingBank };
  for (const m of M) { if (m.date > date) break; b[m.account] += m.amount; }
  return { ...b, total: b.cash + b.bank };
}
// Règle validée : « Trésorerie totale » n’est affichée que si elle diffère du solde disponible.
export function showTotalTreasury(b) { return b.total !== b.cash; }

// ---------- périodes ----------
export function periodOf(view, anchor) {
  if (view === 'day') return { from: anchor, to: anchor, buckets: [{ from: anchor, to: anchor }] };
  if (view === 'week') { const from = addDays(anchor, -dayOfWeek(anchor)); return { from, to: addDays(from, 6), buckets: Array.from({ length: 7 }, (_, i) => ({ from: addDays(from, i), to: addDays(from, i) })) }; }
  if (view === 'month') {
    const from = anchor.slice(0, 8) + '01'; const next = new Date(from + 'T12:00:00Z'); next.setUTCMonth(next.getUTCMonth() + 1);
    const to = addDays(next.toISOString().slice(0, 10), -1); const n = +to.slice(8);
    return { from, to, buckets: Array.from({ length: n }, (_, i) => ({ from: addDays(from, i), to: addDays(from, i) })) };
  }
  if (view === 'year') {
    const y = anchor.slice(0, 4);
    return { from: y + '-01-01', to: y + '-12-31', buckets: Array.from({ length: 12 }, (_, i) => { const m = String(i + 1).padStart(2, '0'); const p = periodOf('month', `${y}-${m}-01`); return { from: p.from, to: p.to }; }) };
  }
  fail('Vue inconnue.');
}
export function shiftAnchor(view, anchor, dir) {
  if (view === 'day') return addDays(anchor, dir);
  if (view === 'week') return addDays(anchor, 7 * dir);
  const d = new Date(anchor.slice(0, 8) + '01T12:00:00Z');
  if (view === 'month') d.setUTCMonth(d.getUTCMonth() + dir); else d.setUTCFullYear(d.getUTCFullYear() + dir);
  return d.toISOString().slice(0, 10);
}
export function previousPeriod(view, anchor) { return periodOf(view, shiftAnchor(view, anchor, -1)); }

// ---------- statistiques ----------
// Fait générateur de la vente = livraison (date de livraison). CA ≠ encaissements.
export function analyze(s) {
  const L = stockLedger(s), M = cashMovements(s);
  const firstOrder = new Map();
  for (const o of s.orders) if (!o.deleted && o.status === 'delivered' && o.clientId) {
    const f = firstOrder.get(o.clientId); if (!f || o.deliveredDate < f) firstOrder.set(o.clientId, o.deliveredDate);
  }
  return { s, L, M, firstOrder };
}

export function stats(A, from, to) {
  const { s, L, M, firstOrder } = A;
  const inP = d => d >= from && d <= to;
  const delivered = s.orders.filter(o => !o.deleted && o.status === 'delivered' && inP(o.deliveredDate));
  const liveOrders = new Set(s.orders.filter(o => !o.deleted).map(o => o.id));
  const rets = s.returns.filter(r => !r.deleted && liveOrders.has(r.orderId) && inP(r.date));
  const grossSales = sum(delivered, lineTotal);
  const returnsAmount = sum(rets, r => r.amount);
  const revenue = grossSales - returnsAmount;
  const ev = L.events.filter(e => inP(e.date));
  const cogs = Math.round(sum(ev.filter(e => e.type === 'out'), e => e.cost) - sum(ev.filter(e => e.type === 'ret'), e => e.cost));
  const stockLoss = Math.round(-sum(ev.filter(e => e.type === 'adj'), e => e.cost) + sum(ev.filter(e => e.type === 'ret' && e.lost), e => e.lost));
  const charges = sum(s.expenses.filter(e => !e.deleted && inP(e.date)), e => e.amount);
  const margin = revenue - cogs;
  const expenses = charges + stockLoss;
  const profit = margin - expenses;
  const mv = M.filter(m => inP(m.date));
  const receipts = sum(mv.filter(m => m.kind === 'receipt'), m => m.amount);
  const refunds = -sum(mv.filter(m => m.kind === 'refund'), m => m.amount);
  const outflows = -sum(mv.filter(m => m.amount < 0 && m.kind !== 'transfer'), m => m.amount);
  const supplierPaid = -sum(mv.filter(m => m.kind === 'supplier'), m => m.amount);
  const cashIn = sum(mv.filter(m => m.account === 'cash' && m.amount > 0), m => m.amount);
  const cashOut = -sum(mv.filter(m => m.account === 'cash' && m.amount < 0), m => m.amount);
  const opening = balancesAt(s, addDays(from, -1), M), closing = balancesAt(s, to, M);
  const purchasesReceived = sum(s.purchases.filter(p => !p.deleted && p.status === 'received' && inP(p.receivedDate)), p => p.totalCost);

  // produits
  const byProduct = new Map();
  const bump = (pid, q, ca) => { const x = byProduct.get(pid) || { productId: pid, qty: 0, revenue: 0, cost: 0 }; x.qty += q; x.revenue += ca; byProduct.set(pid, x); };
  for (const o of delivered) for (const l of o.lines) bump(l.productId, l.qty, l.price);
  for (const r of rets) bump(r.productId, -r.qty, -r.amount);
  for (const e of ev) if (e.type === 'out' || e.type === 'ret') { const x = byProduct.get(e.productId) || (bump(e.productId, 0, 0), byProduct.get(e.productId)); x.cost += e.type === 'out' ? e.cost : -e.cost; }
  const products = [...byProduct.values()].map(x => ({ ...x, cost: Math.round(x.cost), margin: x.revenue - Math.round(x.cost) })).sort((a, b) => b.revenue - a.revenue);

  // clients
  const named = delivered.filter(o => o.clientId);
  const anon = delivered.filter(o => !o.clientId);
  const perClient = new Map();
  for (const o of named) { const x = perClient.get(o.clientId) || { clientId: o.clientId, orders: 0, revenue: 0 }; x.orders++; x.revenue += lineTotal(o); perClient.set(o.clientId, x); }
  const ids = [...perClient.keys()];
  const newClients = ids.filter(id => inP(firstOrder.get(id)));
  const returning = ids.filter(id => firstOrder.get(id) < from);
  const loyal = ids.filter(id => perClient.get(id).orders >= 2);
  const namedRevenue = sum(named, lineTotal);

  return {
    from, to, grossSales, returnsAmount, revenue, cogs, margin,
    markupRate: cogs > 0 ? margin / cogs : null, marginRate: revenue > 0 ? margin / revenue : null,
    charges, stockLoss, expenses, profit, receipts, refunds, netReceipts: receipts - refunds, outflows, supplierPaid, purchasesReceived,
    cashIn, cashOut, opening, closing, orders: delivered.length, avgBasket: delivered.length ? Math.round(grossSales / delivered.length) : 0,
    products,
    clients: {
      orders: named.length, distinct: ids.length, newCount: newClients.length, returningCount: returning.length, loyalCount: loyal.length,
      frequency: ids.length ? named.length / ids.length : 0, avgPerClient: ids.length ? Math.round(namedRevenue / ids.length) : 0,
      anonymousOrders: anon.length, anonymousRevenue: sum(anon, lineTotal),
      top: [...perClient.values()].sort((a, b) => b.revenue - a.revenue)
    }
  };
}

// Détail d’une journée : 4 indicateurs + rapprochement du solde espèces.
export function dayDetail(A, date) {
  const x = stats(A, date, date);
  return { revenue: x.revenue, expenses: x.expenses, profit: x.profit, cashEnd: x.closing.cash, cashStart: x.opening.cash, cashIn: x.cashIn, cashOut: x.cashOut, stats: x };
}

export function series(A, view, anchor) {
  const P = periodOf(view, anchor);
  return P.buckets.map(b => { const x = stats(A, b.from, b.to); return { ...b, revenue: x.revenue, profit: x.profit, cash: x.closing.cash, total: x.closing.total, orders: x.orders }; });
}

// ---------- intégrité : invariants vérifiés après chaque commande ----------
export function integrity(s) {
  const errs = [];
  const aa = activeAllocs(s);
  for (const p of s.payments) if (p.kind === 'in' && !p.cancelled) {
    const used = sum(aa.filter(a => a.paymentId === p.id), a => a.amount);
    if (used > p.amount) errs.push(`Règlement ${p.id} affecté au-delà de son montant.`);
  }
  for (const c of s.clients) if (!c.mergedInto && clientCredit(s, c.id) < 0) errs.push(`Acompte négatif pour ${c.name} : l’opération consommerait un acompte déjà utilisé.`);
  for (const o of s.orders) if (!o.deleted) {
    if (orderBilled(s, o) < 0) errs.push(`Commande ${o.id} : montant facturé négatif.`);
    if (orderDue(s, o) < 0) errs.push(`Commande ${o.id} : réglée au-delà de son montant.`);
    if (o.status === 'delivered' && (!o.deliveredDate || o.deliveredDate < o.date)) errs.push(`Commande ${o.id} : date de livraison incohérente.`);
  }
  for (const r of s.returns) if (!r.deleted) {
    const o = byId(s.orders, r.orderId);
    if (o && !o.deleted && o.status !== 'delivered') errs.push(`Retour ${r.id} sur une commande non livrée.`);
  }
  if (!s.settings.allowNegativeStock) {
    const L = stockLedger(s);
    for (const p of s.products) { const x = L.products.get(p.id); if (x.minQty < -1e-9) errs.push(`Stock insuffisant pour « ${p.name} » (manque ${fmtQty(-x.minQty, p.unit)} au ${fmtDate(x.minDate)}).`); }
  }
  return errs;
}

// Exécute une commande sur une copie ; ne valide que si tous les invariants tiennent.
export function run(state, name, args = {}) {
  need(commands[name], 'Commande inconnue : ' + name);
  const s = structuredClone(state);
  const result = commands[name](s, args);
  const errs = integrity(s);
  if (errs.length) fail(errs[0]);
  s.audit.push({ at: new Date().toISOString(), seq: s.seq, action: name, ref: typeof result === 'string' ? result : args.id || null });
  if (s.audit.length > 2000) s.audit.splice(0, s.audit.length - 2000);
  return { state: s, result };
}
export const COMMANDS = Object.keys(commands);

export function validateShape(s) {
  const keys = ['clients', 'products', 'suppliers', 'orders', 'payments', 'allocations', 'purchases', 'supplierPayments', 'expenses', 'adjustments', 'returns', 'transfers', 'audit'];
  if (!s || s.schema !== SCHEMA || typeof s.settings !== 'object') return false;
  return keys.every(k => Array.isArray(s[k]));
}

// ---------- doublons ----------
export function findDuplicates(s, { name, phone }, exceptId = null) {
  const n = normName(name), ph = normPhone(phone);
  return s.clients.filter(c => !c.mergedInto && c.id !== exceptId && ((ph.length >= 6 && normPhone(c.phone) === ph) || (n && normName(c.name) === n)));
}

// ---------- formats ----------
export function fmtEUR(c, opt = {}) {
  const v = (c || 0) / 100;
  return v.toLocaleString('fr-FR', { style: 'currency', currency: 'EUR', minimumFractionDigits: opt.short && Number.isInteger(v) ? 0 : 2, maximumFractionDigits: 2 }).replace(/ /g, ' ');
}
export function fmtQty(q, unit) {
  if (unit === 'u') return `${round3(q).toLocaleString('fr-FR')} u`;
  const big = unit === 'g' ? 'kg' : 'L';
  return Math.abs(q) >= 1000 ? `${round3(q / 1000).toLocaleString('fr-FR')} ${big}` : `${round3(q).toLocaleString('fr-FR')} ${unit}`;
}
export function fmtDate(d, opt = { day: 'numeric', month: 'short' }) {
  if (!d) return '—';
  return new Date(d + 'T12:00:00Z').toLocaleDateString('fr-FR', { timeZone: 'UTC', ...opt });
}
export function fmtPct(r) { return r == null ? '—' : (r * 100).toLocaleString('fr-FR', { maximumFractionDigits: 1 }) + ' %'; }
export function parseEUR(str) {
  const t = String(str ?? '').replace(/\s|€/g, '').replace(',', '.');
  if (!/^-?\d+(\.\d{1,2})?$/.test(t)) return NaN;
  return Math.round(parseFloat(t) * 100);
}
