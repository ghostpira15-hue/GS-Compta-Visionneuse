// Coffre local : stockage chiffré (PBKDF2-SHA-256 → AES-256-GCM, WebCrypto natif), sauvegardes chiffrées.
// Aucune donnée ne quitte l’appareil. Aucune dépendance externe.
const KEY = 'pulselock.vault.v1';
const FAIL = 'pulselock.fail.v1';
export const ITER = 600000; // recommandation OWASP 2023 pour PBKDF2-SHA-256

const enc = new TextEncoder(), dec = new TextDecoder();
const b64 = u8 => btoa(String.fromCharCode(...u8));
const unb64 = s => Uint8Array.from(atob(s), c => c.charCodeAt(0));
const store = {
  get(k) { try { return localStorage.getItem(k); } catch { return null; } },
  set(k, v) { localStorage.setItem(k, v); },
  del(k) { try { localStorage.removeItem(k); } catch { /* ignore */ } }
};

export async function deriveKey(secret, salt, iter = ITER) {
  const base = await crypto.subtle.importKey('raw', enc.encode(secret), 'PBKDF2', false, ['deriveKey']);
  return crypto.subtle.deriveKey({ name: 'PBKDF2', hash: 'SHA-256', salt, iterations: iter }, base, { name: 'AES-GCM', length: 256 }, false, ['encrypt', 'decrypt']);
}
async function seal(obj, key, salt, iter) {
  const iv = crypto.getRandomValues(new Uint8Array(12));
  const ct = new Uint8Array(await crypto.subtle.encrypt({ name: 'AES-GCM', iv }, key, enc.encode(JSON.stringify(obj))));
  return { kdf: 'PBKDF2-SHA256', iter, salt: b64(salt), iv: b64(iv), ct: b64(ct) };
}
async function open(box, key) {
  const pt = await crypto.subtle.decrypt({ name: 'AES-GCM', iv: unb64(box.iv) }, key, unb64(box.ct));
  return JSON.parse(dec.decode(pt));
}

export function status() {
  const raw = store.get(KEY);
  if (!raw) return 'empty';
  try { return JSON.parse(raw).enc ? 'locked' : 'plain'; } catch { return 'corrupt'; }
}
export function readPlain() { const v = JSON.parse(store.get(KEY)); return v.data; }

// Session : clé dérivée gardée en mémoire seulement pendant le déverrouillage.
let session = null; // { key, salt, iter }
export const hasPin = () => session !== null || status() === 'locked';

export async function unlock(pin) {
  const wait = lockoutLeft(); if (wait > 0) throw new Error(`Trop d’essais. Réessayez dans ${Math.ceil(wait / 1000)} s.`);
  const v = JSON.parse(store.get(KEY));
  const salt = unb64(v.box.salt), key = await deriveKey(pin, salt, v.box.iter);
  try {
    const data = await open(v.box, key);
    session = { key, salt, iter: v.box.iter }; store.del(FAIL);
    return data;
  } catch {
    const f = JSON.parse(store.get(FAIL) || '{"n":0}'); f.n++;
    if (f.n >= 5) f.until = Date.now() + 30000 * 2 ** (f.n - 5);
    store.set(FAIL, JSON.stringify(f));
    throw new Error(f.n >= 5 ? `Code incorrect. Verrouillage ${Math.round(30 * 2 ** (f.n - 5))} s.` : `Code incorrect (${f.n}/5).`);
  }
}
export function lockoutLeft() { const f = JSON.parse(store.get(FAIL) || '{}'); return f.until ? Math.max(0, f.until - Date.now()) : 0; }
export function lock() { session = null; }

export async function setPin(data, pin) {
  const salt = crypto.getRandomValues(new Uint8Array(16));
  session = { key: await deriveKey(pin, salt), salt, iter: ITER };
  await save(data);
}
export async function removePin(data) { session = null; store.set(KEY, JSON.stringify({ enc: false, data })); }

let queue = Promise.resolve();
export function save(data) {
  queue = queue.then(async () => {
    if (session) store.set(KEY, JSON.stringify({ enc: true, box: await seal(data, session.key, session.salt, session.iter), at: Date.now() }));
    else store.set(KEY, JSON.stringify({ enc: false, data, at: Date.now() }));
  });
  return queue;
}
export function wipe() { session = null; store.del(KEY); store.del(FAIL); }

// Sauvegarde exportable chiffrée par une phrase de passe distincte.
export async function exportBackup(data, pass) {
  const salt = crypto.getRandomValues(new Uint8Array(16));
  const box = await seal(data, await deriveKey(pass, salt), salt, ITER);
  return new Blob([JSON.stringify({ format: 'PULSELOCK-BACKUP', v: 1, created: new Date().toISOString(), ...box })], { type: 'application/json' });
}
export async function importBackup(text, pass) {
  let box; try { box = JSON.parse(text); } catch { throw new Error('Fichier illisible.'); }
  if (box.format !== 'PULSELOCK-BACKUP') throw new Error('Ce fichier n’est pas une sauvegarde PulseLock.');
  try { return await open(box, await deriveKey(pass, unb64(box.salt), box.iter)); }
  catch { throw new Error('Phrase de passe incorrecte ou fichier altéré (authentification GCM refusée).'); }
}
