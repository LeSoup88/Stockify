// Data contoh untuk demo: satu household, tiga anggota, barang, Shopping List, pembelian, dan saldo.
// Semuanya dibuat lewat API, jadi aturan aplikasi yang sebenarnya berlaku.
//
// Pakai:  DEMO_PASSWORD="…" node scripts/seed-demo.mjs http://localhost:3000/api/v1
// Alamat server wajib ditulis. Tiga akun baru dibuat; jika salah satu emailnya sudah ada, skrip berhenti
// dan tidak mengubah akun atau household yang sudah ada.
import { randomUUID } from 'node:crypto';

const base = process.argv[2]?.replace(/\/+$/, '');
const password = process.env.DEMO_PASSWORD;
if (!base || !/^https?:\/\//.test(base)) fail('Tulis alamat server, mis. http://localhost:3000/api/v1');
if (!password || password.length < 8) fail('Isi DEMO_PASSWORD (minimal 8 karakter). Password tidak ditulis di repository.');

function fail(message) {
  console.error(message);
  process.exit(1);
}

async function call(token, method, path, body) {
  const res = await fetch(`${base}${path}`, {
    method,
    headers: { ...(body ? { 'content-type': 'application/json' } : {}), ...(token ? { authorization: `Bearer ${token}` } : {}) },
    body: body ? JSON.stringify(body) : undefined,
  });
  const data = res.status === 204 ? null : await res.json().catch(() => null);
  if (!res.ok) throw Object.assign(new Error(`${method} ${path}: ${res.status} ${data?.code ?? ''} ${data?.message ?? ''} ${data?.details ? JSON.stringify(data.details) : ''}`), { code: data?.code });
  return data;
}

const day = (daysAgo) => new Date(Date.now() - daysAgo * 86_400_000).toISOString();

// Satu akun: daftar, simpan token dan id.
async function register(name, email, avatarKey) {
  const { token, user } = await call(null, 'POST', '/auth/register', { name, email, password });
  await call(token, 'PATCH', '/me', { avatarKey });
  return { token, id: user.id, name };
}

try {
  const ani = await register('Ani', 'ani.demo@example.com', 'cat');
  const budi = await register('Budi', 'budi.demo@example.com', 'dog');
  const citra = await register('Citra', 'citra.demo@example.com', 'rabbit');

  const household = await call(ani.token, 'POST', '/households', { name: 'Kos Melati' });
  const h = `/households/${household.id}`;
  for (const person of [budi, citra]) await call(person.token, 'POST', '/households/join', { inviteCode: household.inviteCode });

  // Barang: yang sudah ada dari template dipakai lagi, bukan dibuat dobel.
  const items = new Map((await call(ani.token, 'GET', `${h}/items`)).map((i) => [i.name, i]));
  async function item(who, name, body) {
    const found = items.get(name);
    if (found) return found;
    const created = await call(who.token, 'POST', `${h}/items`, { name, isPersonal: false, ...body });
    items.set(name, created);
    return created;
  }
  const tracked = { quantity: 4, unit: 'buah', lowThreshold: 2 };
  const telur = await item(ani, 'Telur', { categoryId: 4, iconKey: 'egg', ...tracked, unit: 'butir' });
  const beras = await item(ani, 'Beras', { categoryId: 4, iconKey: 'wheat', ...tracked, unit: 'kg' });
  const gas = await item(ani, 'Gas LPG', { categoryId: 1, iconKey: 'flame', ...tracked, unit: 'tabung' });
  const galon = await item(ani, 'Galon', { categoryId: 1, iconKey: 'droplets', ...tracked, unit: 'galon' });
  const sabun = await item(ani, 'Sabun', { categoryId: 3, iconKey: 'soap-dispenser-droplet', status: 'aman' });
  const pasta = await item(ani, 'Pasta Gigi', { categoryId: 3, iconKey: 'smile', status: 'aman' });
  const sampo = await call(budi.token, 'POST', `${h}/items`, { name: 'Sampo Budi', categoryId: 3, iconKey: 'shower-head', isPersonal: true, status: 'aman' });

  // Barang yang dilacak butuh jumlah di baris pembelian, yang tidak dilacak tidak boleh punya.
  const line = (i, price, quantity = 1) => ({ itemId: i.id, price, ...(i.quantity === null ? {} : { quantity }) });
  const all = [ani.id, budi.id, citra.id];
  const buy = (who, body) => call(who.token, 'POST', `${h}/purchases`, { id: randomUUID(), ...body });
  await buy(ani, { purchasedAt: day(6), payerId: ani.id, participantIds: all, lines: [line(telur, 28_000, 10), line(beras, 70_000, 5)] });
  await buy(budi, { purchasedAt: day(4), payerId: budi.id, participantIds: all, lines: [line(galon, 22_000, 2)] });
  await buy(citra, { purchasedAt: day(3), payerId: citra.id, participantIds: [ani.id, citra.id], lines: [line(sabun, 12_000), line(pasta, 15_000)] });
  await buy(budi, { purchasedAt: day(1), payerId: budi.id, participantIds: all, lines: [line(gas, 24_000), line(sampo, 30_000)] });

  // Satu pelunasan tunai yang sudah dicatat, sisanya sengaja belum lunas.
  await call(ani.token, 'POST', `${h}/settlements/cash`, { id: randomUUID(), fromUserId: citra.id, amount: 10_000 });

  // Shopping List: Galon habis dan Pasta Gigi hampir habis masuk otomatis; Budi mengklaim galon.
  await call(ani.token, 'PUT', `${h}/items/${galon.id}/quantity`, { quantity: 0 });
  await call(ani.token, 'PUT', `${h}/items/${pasta.id}/status`, { status: 'hampir_habis' });
  await call(ani.token, 'POST', `${h}/items/${telur.id}/use`);
  const entries = await call(ani.token, 'GET', `${h}/shopping-list`);
  const galonEntry = entries.find((e) => e.item?.id === galon.id);
  if (galonEntry) await call(budi.token, 'POST', `${h}/shopping-list/${galonEntry.id}/claim`);
  const lampu = await call(ani.token, 'POST', `${h}/shopping-list`, { name: 'Lampu kamar mandi' });
  await call(citra.token, 'POST', `${h}/shopping-list/${lampu.id}/claim`);

  console.log(`Selesai. Household "Kos Melati" dengan tiga akun:\n  ani.demo@example.com (owner)\n  budi.demo@example.com\n  citra.demo@example.com\nPassword: nilai DEMO_PASSWORD yang kamu berikan.`);
} catch (error) {
  fail(`Gagal: ${error.message}${error.code === 'EMAIL_TAKEN' ? '\nAkun demo sudah ada di server ini. Tidak ada akun atau household lama yang diubah.' : ''}`);
}
