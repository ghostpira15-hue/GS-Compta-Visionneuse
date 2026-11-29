// Jeu d’essai fictif et déterministe (aucune donnée réelle).
import { emptyState, run, addDays } from './core.js';

export function demoState(today) {
  let s = emptyState();
  const r = (n, a) => { const x = run(s, n, a); s = x.state; return x.result; };
  let seed = 42; const rnd = () => ((seed = (seed * 1103515245 + 12345) % 2147483648) / 2147483648);
  const pick = a => a[Math.floor(rnd() * a.length)];
  const start = addDays(today, -44);
  r('setSettings', { openingDate: start, openingCash: 50000, openingBank: 120000 });

  const f1 = r('addSupplier', { name: 'Maison Arômes' }), f2 = r('addSupplier', { name: 'Atelier Verre & Co' });
  const P = [
    r('addProduct', { name: 'Café grains Moka', category: 'Épicerie', unit: 'g', lowStock: 1500, presets: [{ qty: 250, price: 650 }, { qty: 500, price: 1200 }, { qty: 1000, price: 2200 }] }),
    r('addProduct', { name: 'Thé vert Sencha', category: 'Épicerie', unit: 'g', lowStock: 500, presets: [{ qty: 100, price: 590 }, { qty: 250, price: 1350 }] }),
    r('addProduct', { name: 'Huile d’olive AOP', category: 'Épicerie', unit: 'mL', lowStock: 3000, presets: [{ qty: 500, price: 1100 }, { qty: 1000, price: 1950 }] }),
    r('addProduct', { name: 'Coffret dégustation', category: 'Cadeaux', unit: 'u', lowStock: 3, presets: [{ qty: 1, price: 3900 }, { qty: 2, price: 7400 }] })
  ];
  const cost = [1.6, 3.2, 0.9, 1850]; // centimes par g / mL / unité
  const sup = [f1, f1, f1, f2];
  P.forEach((p, i) => r('addAdjustment', { date: start, productId: p, qty: [6000, 2000, 10000, 12][i], reason: 'initial', unitCost: cost[i] }));

  const names = [['Camille Martin', '06 12 34 56 78', '12 rue des Lilas'], ['Hugo Bernard', '06 98 76 54 32', '4 av. Foch'], ['Léa Petit', '07 11 22 33 44', '8 place du Marché'], ['Nora Diallo', '06 55 44 33 22', '21 bd Victor-Hugo'], ['Yanis Robert', '', '3 impasse des Pins'], ['Inès Moreau', '06 01 02 03 04', '17 rue Pasteur'], ['Tom Laurent', '07 70 70 70 70', '9 rue Neuve']];
  const C = names.map(([name, phone, address]) => r('addClient', { name, phone, address }));
  const addrOf = id => names[C.indexOf(id)][2];

  for (let d = 0; d <= 44; d++) {
    const date = addDays(start, d);
    if (d % 9 === 3) P.forEach((p, i) => { if (i < 3 || d % 18 === 3) r('addPurchase', { date, supplierId: sup[i], productId: p, qty: [3000, 1000, 6000, 6][i], totalCost: Math.round([3000, 1000, 6000, 6][i] * cost[i] * (0.95 + rnd() * 0.15)), status: 'received' }); });
    if (d % 7 === 5) r('addSupplierPayment', { date, supplierId: f1, amount: 9000 + Math.round(rnd() * 3000), method: 'transfer' });
    if (d % 6 === 2) r('addExpense', { date, label: pick(['Carburant', 'Emballages', 'Téléphone', 'Parking']), category: 'Frais', amount: 800 + Math.round(rnd() * 2500), method: rnd() < 0.6 ? 'cash' : 'card' });
    if (d % 10 === 9) r('addTransfer', { date, from: 'cash', to: 'bank', amount: 15000 });
    const n = 1 + Math.floor(rnd() * (d > 30 ? 4 : 3));
    for (let k = 0; k < n; k++) {
      const pi = Math.floor(rnd() * 4), pr = s.products.find(x => x.id === P[pi]).presets;
      const ps = pick(pr); const anon = rnd() < 0.12;
      const cl = anon ? null : C[Math.min(C.length - 1, Math.floor(rnd() * rnd() * (C.length + 1) + (d > 25 ? 0 : 0)))];
      const delivered = d < 43 || rnd() < 0.4;
      const mode = anon ? 'full' : rnd() < 0.62 ? 'full' : rnd() < 0.6 ? 'partial' : 'none';
      const amt = mode === 'full' ? ps.price : mode === 'partial' ? Math.round(ps.price * 0.4) : 0;
      try {
        r('addOrder', { date, clientId: cl, address: cl ? addrOf(cl) : '', lines: [{ productId: P[pi], qty: ps.qty, price: ps.price }], status: delivered ? 'delivered' : 'pending', pay: amt ? { amount: amt, method: rnd() < 0.7 ? 'cash' : 'card' } : null });
      } catch { /* rupture simulée : vente non enregistrée */ }
    }
    if (d % 8 === 6) { // règlement de créances
      const debtor = s.orders.find(o => !o.deleted && o.status === 'delivered' && o.clientId && o.lines[0].price > 0 && dueOf(s, o) > 0);
      if (debtor) r('addPayment', { date, clientId: debtor.clientId, amount: dueOf(s, debtor), method: 'cash', allocations: [{ orderId: debtor.id, amount: dueOf(s, debtor) }] });
    }
  }
  // Nouvelle cliente récente (statistiques « nouveaux clients »)
  const nc = r('addClient', { name: 'Sarah Lemoine', phone: '06 44 55 66 77', address: '5 allée des Tilleuls' });
  r('addOrder', { date: addDays(today, -5), clientId: nc, address: '5 allée des Tilleuls', lines: [{ productId: P[0], qty: 500, price: 1200 }], status: 'delivered', pay: { amount: 1200, method: 'cash' } });
  r('addOrder', { date: addDays(today, -1), clientId: nc, address: '5 allée des Tilleuls', lines: [{ productId: P[1], qty: 250, price: 1350 }], status: 'delivered' });
  // Acompte non affecté pour illustrer la proposition d’affectation
  r('addPayment', { date: today, clientId: C[1], amount: 2000, method: 'cash' });
  r('addAdjustment', { date: addDays(today, -3), productId: P[1], qty: -50, reason: 'casse', note: 'Sachet abîmé' });
  r('addPurchase', { date: addDays(today, -1), supplierId: f1, productId: P[0], qty: 2000, totalCost: 3300 });
  return s;
}
function dueOf(s, o) {
  const paid = s.allocations.filter(a => a.orderId === o.id && !a.cancelled).reduce((t, a) => t + a.amount, 0);
  return o.lines.reduce((t, l) => t + l.price, 0) - paid;
}
