// Recette automatisée du moteur PulseLock — `node --test pulse/tests/`
import test from 'node:test';
import assert from 'node:assert/strict';
import * as C from '../core.js';

const D = '2026-10-14';
function base() {
  let s = C.emptyState();
  const r = (n, a) => { const x = C.run(s, n, a); s = x.state; return x.result; };
  s = C.run(s, 'setSettings', { openingDate: '2026-10-01', openingCash: 10000, openingBank: 0 }).state;
  const sup = r('addSupplier', { name: 'Fournisseur A' });
  const p = r('addProduct', { name: 'Produit A', category: 'Cat', unit: 'g' });
  const cl = r('addClient', { name: 'Client 1', phone: '06 11 22 33 44', address: '1 rue A' });
  return { get s() { return s; }, r, sup, p, cl };
}

test('Exemple validé du bilan : facturé 620 €, encaissé 320 €, net à recevoir 300 €', () => {
  const t = base();
  t.r('addPurchase', { date: '2026-10-01', supplierId: t.sup, productId: t.p, qty: 1000, totalCost: 10000, status: 'received' });
  const A = t.r('addOrder', { date: D, clientId: t.cl, lines: [{ productId: t.p, qty: 10, price: 15000 }], status: 'delivered', pay: { amount: 10000, method: 'cash' } });
  const B = t.r('addOrder', { date: D, clientId: t.cl, lines: [{ productId: t.p, qty: 10, price: 17000 }], status: 'delivered' });
  const Cc = t.r('addOrder', { date: D, clientId: t.cl, lines: [{ productId: t.p, qty: 10, price: 30000 }], status: 'delivered', pay: { amount: 10000, method: 'cash' } });
  t.r('addPayment', { date: D, clientId: t.cl, amount: 12000, method: 'cash' }); // acompte non affecté
  let R = C.receivables(t.s);
  assert.equal(R.billed, 62000); assert.equal(R.due, 42000); assert.equal(R.credits, 12000); assert.equal(R.net, 30000);
  const cashBefore = C.balancesAt(t.s, D).cash;
  t.r('allocateCredit', { clientId: t.cl, orderId: A, amount: 5000, date: D });
  t.r('allocateCredit', { clientId: t.cl, orderId: B, amount: 7000, date: D });
  const o = id => t.s.orders.find(x => x.id === id);
  assert.deepEqual([A, B, Cc].map(id => C.orderDue(t.s, o(id))), [0, 10000, 20000]);
  assert.equal(C.clientCredit(t.s, t.cl), 0);
  R = C.receivables(t.s);
  assert.equal(R.net, 30000);
  const st = C.stats(C.analyze(t.s), D, D);
  assert.equal(st.receipts, 32000, 'total encaissé reste 320 €');
  assert.equal(C.balancesAt(t.s, D).cash, cashBefore, 'une affectation ne crée aucun encaissement');
});

test('Stock : commande en attente = sortie prévue, livraison = sortie physique, pas de double décompte', () => {
  const t = base();
  t.r('addPurchase', { date: '2026-10-02', supplierId: t.sup, productId: t.p, qty: 100, totalCost: 5000, status: 'received' });
  const o = t.r('addOrder', { date: D, clientId: t.cl, lines: [{ productId: t.p, qty: 30, price: 3000 }], status: 'pending', pay: { amount: 3000, method: 'cash' } });
  let v = C.stockView(t.s)[0];
  assert.equal(v.physical, 100); assert.equal(v.reserved, 30); assert.equal(v.available, 70);
  t.r('deliverOrder', { id: o, date: D });
  v = C.stockView(t.s)[0];
  assert.equal(v.physical, 70); assert.equal(v.reserved, 0); assert.equal(v.available, 70);
  assert.throws(() => t.r('deliverOrder', { id: o, date: D }), /déjà livrée/);
});

test('Réassort : entre en stock seulement à réception confirmée ; prévisionnel inclut les entrées prévues', () => {
  const t = base();
  const a = t.r('addPurchase', { date: '2026-10-02', supplierId: t.sup, productId: t.p, qty: 500, totalCost: 2500 });
  let v = C.stockView(t.s)[0];
  assert.equal(v.physical, 0); assert.equal(v.incoming, 500); assert.equal(v.forecast, 500);
  assert.equal(C.payables(t.s).debt, 0, 'pas de dette avant réception');
  t.r('receivePurchase', { id: a, date: '2026-10-03' });
  v = C.stockView(t.s)[0];
  assert.equal(v.physical, 500); assert.equal(v.incoming, 0);
  assert.equal(C.payables(t.s).debt, 2500);
});

test('Coût moyen pondéré et prix de vente moyen pondéré', () => {
  const t = base();
  t.r('addPurchase', { date: '2026-10-02', supplierId: t.sup, productId: t.p, qty: 100, totalCost: 1000, status: 'received' }); // 0,10 €/g
  t.r('addPurchase', { date: '2026-10-03', supplierId: t.sup, productId: t.p, qty: 300, totalCost: 6000, status: 'received' }); // 0,20 €/g
  let v = C.stockView(t.s)[0];
  assert.equal(v.cmp, 17.5); // (1000+6000)/400 centimes/g
  assert.equal(v.value, 7000);
  t.r('addOrder', { date: '2026-10-04', clientId: t.cl, lines: [{ productId: t.p, qty: 100, price: 4000 }], status: 'delivered', pay: { amount: 4000, method: 'cash' } });
  t.r('addOrder', { date: '2026-10-04', clientId: t.cl, lines: [{ productId: t.p, qty: 50, price: 3000 }], status: 'delivered', pay: { amount: 3000, method: 'card' } });
  v = C.stockView(t.s)[0];
  assert.equal(v.physical, 250);
  assert.ok(Math.abs(v.avgPrice - 7000 / 150) < 1e-9);
  assert.equal(v.value, 4375); // 250 × 17,5
  const st = C.stats(C.analyze(t.s), '2026-10-04', '2026-10-04');
  assert.equal(st.revenue, 7000); assert.equal(st.cogs, 2625); assert.equal(st.margin, 4375);
  assert.ok(Math.abs(st.marginRate - 4375 / 7000) < 1e-9, 'taux de marque = marge / CA');
  assert.ok(Math.abs(st.markupRate - 4375 / 2625) < 1e-9, 'taux de marge = marge / coût');
});

test('Stock insuffisant : la livraison est refusée et l’état reste intact', () => {
  const t = base();
  const before = t.s;
  assert.throws(() => t.r('addOrder', { date: D, clientId: t.cl, lines: [{ productId: t.p, qty: 1, price: 100 }], status: 'delivered' }), /Stock insuffisant/);
  assert.equal(t.s, before);
});

test('CA ≠ encaissements : vente différée = créance sans entrée de cash', () => {
  const t = base();
  t.r('addPurchase', { date: '2026-10-02', supplierId: t.sup, productId: t.p, qty: 100, totalCost: 1000, status: 'received' });
  t.r('addOrder', { date: D, clientId: t.cl, lines: [{ productId: t.p, qty: 10, price: 5000 }], status: 'delivered' });
  const st = C.stats(C.analyze(t.s), D, D);
  assert.equal(st.revenue, 5000); assert.equal(st.receipts, 0);
  assert.equal(C.receivables(t.s).due, 5000);
});

test('Vente anonyme : règlement intégral obligatoire', () => {
  const t = base();
  t.r('addPurchase', { date: '2026-10-02', supplierId: t.sup, productId: t.p, qty: 100, totalCost: 1000, status: 'received' });
  assert.throws(() => t.r('addOrder', { date: D, lines: [{ productId: t.p, qty: 1, price: 500 }], status: 'delivered', pay: { amount: 200, method: 'cash' } }), /anonyme/);
  t.r('addOrder', { date: D, lines: [{ productId: t.p, qty: 1, price: 500 }], status: 'delivered', pay: { amount: 500, method: 'cash' } });
});

test('Annulation de règlement traçable : affectations levées, créance rétablie, cash corrigé', () => {
  const t = base();
  t.r('addPurchase', { date: '2026-10-02', supplierId: t.sup, productId: t.p, qty: 100, totalCost: 1000, status: 'received' });
  const o = t.r('addOrder', { date: D, clientId: t.cl, lines: [{ productId: t.p, qty: 10, price: 5000 }], status: 'delivered', pay: { amount: 5000, method: 'cash' } });
  const pid = t.s.payments[0].id;
  assert.throws(() => t.r('cancelPayment', { id: pid, reason: '' }), /Motif/);
  t.r('cancelPayment', { id: pid, reason: 'Billet refusé' });
  const p = t.s.payments[0];
  assert.equal(p.cancelled, true); assert.equal(p.cancelReason, 'Billet refusé');
  assert.equal(C.orderDue(t.s, t.s.orders.find(x => x.id === o)), 5000);
  assert.equal(C.balancesAt(t.s, D).cash, 10000);
  assert.ok(t.s.audit.some(a => a.action === 'cancelPayment'));
});

test('Annuler un règlement dont l’acompte a été remboursé est refusé', () => {
  const t = base();
  const pid = t.r('addPayment', { date: D, clientId: t.cl, amount: 3000, method: 'cash' });
  t.r('refundClient', { date: D, clientId: t.cl, amount: 3000, method: 'cash' });
  assert.throws(() => t.r('cancelPayment', { id: pid, reason: 'erreur' }), /Acompte négatif/);
});

test('Retour client : CA réduit, remise en stock au coût de sortie, excédent payé → acompte', () => {
  const t = base();
  t.r('addPurchase', { date: '2026-10-02', supplierId: t.sup, productId: t.p, qty: 100, totalCost: 2000, status: 'received' });
  const o = t.r('addOrder', { date: D, clientId: t.cl, lines: [{ productId: t.p, qty: 20, price: 6000 }], status: 'delivered', pay: { amount: 6000, method: 'cash' } });
  t.r('addReturn', { date: D, orderId: o, productId: t.p, qty: 5, amount: 1500, restock: true });
  const st = C.stats(C.analyze(t.s), D, D);
  assert.equal(st.revenue, 4500); assert.equal(st.cogs, 300);
  assert.equal(C.stockView(t.s)[0].physical, 85);
  assert.equal(C.clientCredit(t.s, t.cl), 1500, 'trop-perçu devenu acompte');
  assert.throws(() => t.r('addReturn', { date: D, orderId: o, productId: t.p, qty: 20, amount: 0 }), /supérieure/);
});

test('Ajustement de stock (casse) : perte valorisée au CMP, intégrée aux dépenses', () => {
  const t = base();
  t.r('addPurchase', { date: '2026-10-02', supplierId: t.sup, productId: t.p, qty: 100, totalCost: 2000, status: 'received' });
  t.r('addAdjustment', { date: D, productId: t.p, qty: -10, reason: 'casse' });
  const st = C.stats(C.analyze(t.s), D, D);
  assert.equal(st.stockLoss, 200); assert.equal(st.expenses, 200); assert.equal(st.profit, -200);
  assert.equal(C.stockView(t.s)[0].physical, 90);
});

test('Corbeille réversible ; restauration refusée si elle casserait un acompte', () => {
  const t = base();
  const pid = t.r('addPayment', { date: D, clientId: t.cl, amount: 1000, method: 'cash' });
  t.r('addPurchase', { date: '2026-10-02', supplierId: t.sup, productId: t.p, qty: 100, totalCost: 1000, status: 'received' });
  const o1 = t.r('addOrder', { date: D, clientId: t.cl, lines: [{ productId: t.p, qty: 1, price: 1000 }], status: 'pending', useCredit: 1000 });
  t.r('trashOrder', { id: o1 });
  assert.equal(C.clientCredit(t.s, t.cl), 1000, 'acompte libéré');
  const o2 = t.r('addOrder', { date: D, clientId: t.cl, lines: [{ productId: t.p, qty: 1, price: 1000 }], status: 'pending', useCredit: 1000 });
  assert.throws(() => t.r('restoreOrder', { id: o1 }), /affecté au-delà|Acompte négatif/);
  t.r('trashOrder', { id: o2 });
  t.r('restoreOrder', { id: o1 });
  assert.equal(C.orderDue(t.s, t.s.orders.find(x => x.id === o1)), 0);
  assert.ok(pid);
});

test('Solde de fin de journée ≠ bénéfice du jour', () => {
  const t = base();
  t.r('addPurchase', { date: D, supplierId: t.sup, productId: t.p, qty: 100, totalCost: 4000, status: 'received' });
  t.r('addSupplierPayment', { date: D, supplierId: t.sup, amount: 4000, method: 'cash' });
  t.r('addOrder', { date: D, clientId: t.cl, lines: [{ productId: t.p, qty: 10, price: 2000 }], status: 'delivered', pay: { amount: 1000, method: 'cash' } });
  t.r('addExpense', { date: D, label: 'Carburant', amount: 300, method: 'cash' });
  const d = C.dayDetail(C.analyze(t.s), D);
  assert.equal(d.revenue, 2000); assert.equal(d.expenses, 300); assert.equal(d.profit, 2000 - 400 - 300);
  assert.equal(d.cashEnd, 10000 - 4000 + 1000 - 300);
  assert.equal(d.cashStart + d.cashIn - d.cashOut, d.cashEnd, 'rapprochement espèces');
});

test('Trésorerie totale affichée seulement si distincte du solde disponible', () => {
  const t = base();
  assert.equal(C.showTotalTreasury(C.balancesAt(t.s, D)), false);
  t.r('addTransfer', { date: D, from: 'cash', to: 'bank', amount: 2000 });
  const b = C.balancesAt(t.s, D);
  assert.equal(b.cash, 8000); assert.equal(b.total, 10000); assert.equal(C.showTotalTreasury(b), true);
});

test('Dettes fournisseurs : impayé / partiel / réglé en FIFO, avance si payé avant réception', () => {
  const t = base();
  t.r('addPurchase', { date: '2026-10-02', supplierId: t.sup, productId: t.p, qty: 10, totalCost: 1000, status: 'received' });
  t.r('addPurchase', { date: '2026-10-03', supplierId: t.sup, productId: t.p, qty: 10, totalCost: 1000, status: 'received' });
  t.r('addSupplierPayment', { date: D, supplierId: t.sup, amount: 1500, method: 'transfer' });
  const v = C.supplierView(t.s, t.sup);
  assert.deepEqual(v.rows.map(r => r.payState), ['paid', 'partial']);
  assert.equal(v.debt, 500);
  t.r('addSupplierPayment', { date: D, supplierId: t.sup, amount: 1000, method: 'transfer' });
  assert.equal(C.supplierView(t.s, t.sup).advance, 500);
  assert.equal(C.balancesAt(t.s, D).bank, -2500);
});

test('Statistiques clients : distincts, nouveaux, récurrents, fidèles, fréquence, anonymes', () => {
  const t = base();
  const c2 = t.r('addClient', { name: 'Client 2' });
  t.r('addPurchase', { date: '2026-10-01', supplierId: t.sup, productId: t.p, qty: 1000, totalCost: 1000, status: 'received' });
  const sell = (date, clientId, price) => t.r('addOrder', { date, clientId, lines: [{ productId: t.p, qty: 1, price }], status: 'delivered', pay: { amount: price, method: 'cash' } });
  sell('2026-10-05', t.cl, 1000);           // client 1 déjà client avant la semaine
  sell('2026-10-13', t.cl, 2000);
  sell('2026-10-14', t.cl, 2000);
  sell('2026-10-14', c2, 3000);             // client 2 nouveau
  sell('2026-10-15', null, 500);            // anonyme
  const P = C.periodOf('week', '2026-10-14');
  assert.equal(P.from, '2026-10-12'); assert.equal(P.to, '2026-10-18');
  const k = C.stats(C.analyze(t.s), P.from, P.to).clients;
  assert.equal(k.orders, 3); assert.equal(k.distinct, 2);
  assert.equal(k.newCount, 1); assert.equal(k.returningCount, 1); assert.equal(k.loyalCount, 1);
  assert.equal(k.frequency, 1.5); assert.equal(k.avgPerClient, 3500);
  assert.equal(k.anonymousOrders, 1); assert.equal(k.anonymousRevenue, 500);
});

test('Dédoublonnage : détection par téléphone/nom normalisés et fusion des pièces', () => {
  const t = base();
  assert.equal(C.findDuplicates(t.s, { name: 'x', phone: '+33 6 11 22 33 44' }).length, 1);
  assert.equal(C.findDuplicates(t.s, { name: '  CLIENT 1 ', phone: '' }).length, 1);
  const c2 = t.r('addClient', { name: 'Client Un' });
  t.r('addPayment', { date: D, clientId: c2, amount: 700, method: 'cash' });
  t.r('mergeClients', { keepId: t.cl, dropId: c2 });
  assert.equal(C.clientCredit(t.s, t.cl), 700);
});

test('Périodes et comparaison', () => {
  assert.equal(C.periodOf('month', '2026-02-10').to, '2026-02-28');
  assert.equal(C.periodOf('month', '2028-02-10').buckets.length, 29);
  assert.equal(C.previousPeriod('month', '2026-01-15').from, '2025-12-01');
  assert.equal(C.periodOf('year', '2026-06-01').buckets[11].to, '2026-12-31');
});

test('Formats et saisie en euros', () => {
  assert.equal(C.parseEUR('12,5'), 1250); assert.equal(C.parseEUR('1 250,00 €'), 125000);
  assert.ok(Number.isNaN(C.parseEUR('12,345'))); assert.ok(Number.isNaN(C.parseEUR('abc')));
  assert.equal(C.fmtQty(1500, 'g'), '1,5 kg'); assert.equal(C.fmtQty(250, 'mL'), '250 mL');
  assert.equal(C.parseEUR('0,1') + C.parseEUR('0,2'), 30, 'pas d’erreur flottante');
});

test('Intégrité globale sur le jeu d’essai complet', async () => {
  const { demoState } = await import('../demo.js');
  const s = demoState('2026-10-14');
  assert.deepEqual(C.integrity(s), []);
  const A = C.analyze(s);
  const st = C.stats(A, '2026-10-01', '2026-10-31');
  assert.equal(st.margin, st.revenue - st.cogs);
  assert.equal(st.profit, st.margin - st.expenses);
  assert.equal(st.opening.cash + st.cashIn - st.cashOut, st.closing.cash);
});
