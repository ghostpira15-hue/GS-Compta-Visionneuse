// Recette de bout en bout dans Chromium, gabarit téléphone Android (393×873).
// Usage : node pulse/tests/e2e.cjs <url-de-base> <dossier-captures>
const { chromium } = require('playwright');
const assert = require('assert');
const [base, out] = process.argv.slice(2);
const results = [];
const step = async (name, fn) => { try { await fn(); results.push(['✔', name]); } catch (e) { results.push(['✘', name, e.message]); throw e; } };

(async () => {
  const browser = await chromium.launch();
  const ctx = await browser.newContext({ viewport: { width: 393, height: 873 }, deviceScaleFactor: 2, isMobile: true, hasTouch: true, locale: 'fr-FR', userAgent: 'Mozilla/5.0 (Linux; Android 14; Redmi Note 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36' });
  const page = await ctx.newPage();
  const errors = [];
  page.on('pageerror', e => errors.push(e.message));
  page.on('console', m => { if (m.type() === 'error') errors.push(m.text()); });
  const shot = async n => { await page.evaluate(() => document.querySelectorAll('.toast').forEach(t => t.remove())); return page.screenshot({ path: `${out}/${n}.png` }); };
  const tap = sel => page.locator(sel).first().click();
  const pin = async code => { for (const d of code) await page.click(`.pad button[aria-label="${d}"]`); };
  const S = () => page.evaluate(() => window.__pulse.state);
  const core = (fn, ...a) => page.evaluate(([f, a]) => { const C = window.__pulse.core, s = window.__pulse.state; return new Function('C', 's', 'a', f)(C, s, a); }, [fn, a]);

  try {
    await step('Ouverture hors compte, écran d’accueil PulseLock', async () => {
      await page.goto(base + '/pulse/index.html'); await page.waitForSelector('#lock:not(.hidden)'); await shot('01-bienvenue');
    });
    await step('Jeu d’essai + création d’un code à 6 chiffres (double saisie)', async () => {
      await page.getByText('Découvrir avec le jeu d’essai').click();
      await pin('246810'); await page.getByText('Valider').click(); await pin('246810'); await page.getByText('Valider').click();
      await page.waitForSelector('#app:not(.hidden) .orbit', { timeout: 20000 });
    });
    await step('Accueil : sphère « Espèces disponibles » = solde calculé par le moteur', async () => {
      const shown = (await page.locator('.sphere.main .v').innerText()).replace(/\s/g, '');
      const exp = (await core("const d=new Date();const t=`${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}`;return C.fmtEUR(C.balancesAt(s,t).cash)")).replace(/\s/g, '');
      assert.equal(shown, exp); await shot('02-accueil');
    });
    await step('Données chiffrées au repos (aucun nom de client en clair)', async () => {
      const raw = await page.evaluate(() => localStorage.getItem('pulselock.vault.v1'));
      assert.ok(raw.includes('"enc":true')); assert.ok(!raw.includes('Camille'));
    });
    await step('Journal : jours dépliables, client puis adresse, quantité et montant à droite', async () => {
      await tap('.tab[data-tab=journal]'); await page.waitForSelector('details.day'); await shot('03-journal');
      await tap('.chip:has-text("En attente")'); await shot('03b-journal-attente'); await tap('.chip:has-text("Toutes")');
    });
    await step('Fiche commande et actions', async () => {
      await tap('details.day[open] .row'); await page.waitForSelector('.sheet'); await page.waitForTimeout(350); await shot('04-fiche-commande'); await tap('.sheet .iconbtn[aria-label=Fermer]');
    });
    let before;
    await step('Ajouter : client, catalogue, suggestion, règlement partiel, récapitulatif avec impacts', async () => {
      before = (await S()).orders.length;
      await tap('.tab[data-tab=add]');
      await page.locator('main select').first().selectOption({ label: 'Camille Martin · 06 12 34 56 78' });
      await page.locator('main select').nth(1).selectOption({ index: 1 });
      await tap('.chips.wrap .chip'); await page.getByText('Ajouter cette ligne').click();
      await page.getByRole('button', { name: 'Partiel', exact: true }).click();
      await page.locator('label:has-text("Montant reçu maintenant") input').fill('2,00');
      await shot('05-ajouter');
      await page.getByText('Voir le récapitulatif').click(); await page.waitForSelector('.sheet'); await page.waitForTimeout(350); await shot('06-recapitulatif');
      await page.getByText('Valider la commande').click(); await page.waitForTimeout(300);
      const s = await S(); assert.equal(s.orders.length, before + 1);
      assert.deepEqual(await core('return C.integrity(s)'), []);
      const o = s.orders[s.orders.length - 1]; assert.equal(await core('const o=s.orders[s.orders.length-1];return C.orderPaid(s,o)'), 200); assert.equal(o.status, 'delivered');
    });
    await step('Stocks : physique / réservé / disponible / prévisionnel, fiche produit', async () => {
      await tap('.tab[data-tab=stocks]'); await page.waitForSelector('.prod'); await shot('07-stocks');
      await tap('.prod'); await page.waitForSelector('.sheet'); await page.waitForTimeout(350); await shot('08-fiche-produit'); await tap('.sheet .iconbtn[aria-label=Fermer]');
    });
    await step('Statistiques : 3 interactions (toucher un point, comparer, ouvrir la période)', async () => {
      await tap('.tab[data-tab=stats]'); await page.waitForSelector('svg.chart');
      await page.locator('rect.hit').nth(1).click(); await page.waitForSelector('.tip'); await shot('09-stats-semaine');
      await page.getByText('Ouvrir la période détaillée').click(); await page.waitForSelector('text=Détail de la journée'); await shot('10-stats-jour');
      await page.getByRole('button', { name: 'Mois', exact: true }).click(); await page.evaluate(() => window.scrollTo(0, 1350)); await shot('11-stats-clients');
    });
    await step('Clients & créances : facturé / réglé / net à recevoir', async () => {
      await tap('#btnMenu'); await page.getByText('Clients & créances').click(); await page.waitForSelector('text=Net à recevoir'); await page.waitForTimeout(400); await shot('12-clients');
      const R = await core('return C.receivables(s)'); assert.equal(R.net, R.billed - R.paid - R.credits);
    });
    await step('Contrôle d’intégrité : tous les contrôles au vert', async () => {
      await tap('#btnMenu'); await page.getByText('Contrôle d’intégrité').click(); await page.waitForSelector('.ico'); await page.waitForTimeout(400);
      assert.equal(await page.locator('main .ico.unpaid').count(), 0); await shot('13-integrite');
    });
    await step('Verrouillage : mauvais code refusé, bon code accepté', async () => {
      await tap('#btnLock'); await page.waitForSelector('#lock:not(.hidden)');
      assert.equal(await page.evaluate(() => window.__pulse.state), null, 'données effacées de la mémoire');
      await pin('111111'); await page.getByText('Déverrouiller').click(); await page.waitForSelector('text=Code incorrect'); await shot('14-verrou');
      await pin('246810'); await page.getByText('Déverrouiller').click(); await page.waitForSelector('#app:not(.hidden) main h1', { timeout: 20000 });
      assert.ok((await S()).orders.length > 0, 'données déchiffrées');
    });
    await step('Hors ligne : rechargement en mode avion via le service worker', async () => {
      await page.evaluate(() => navigator.serviceWorker.ready); await page.reload(); await page.waitForSelector('#lock:not(.hidden)');
      await ctx.setOffline(true); await page.reload(); await page.waitForSelector('.pad', { timeout: 10000 }); await ctx.setOffline(false);
    });
    await step('Aucune erreur JavaScript pendant la recette', async () => { assert.deepEqual(errors, []); });
  } catch (e) { /* consigné */ }
  await browser.close();
  for (const r of results) console.log(r.join('  '));
  process.exit(results.some(r => r[0] === '✘') ? 1 : 0);
})();
