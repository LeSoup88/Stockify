import { randomUUID } from 'node:crypto';
import type { INestApplication } from '@nestjs/common';
import { PrismaService } from '../src/prisma/prisma.service.js';
import { bearer, http, kosMelati, type Person, startApp, struk, TELUR } from './helpers.js';

type Line = { name: string | null; price: number; isMasked: boolean };
type Purchase = { id: string; total: number; lines: Line[]; shares: { userId: string; amount: number }[] };

describe('pembelian', () => {
  let app: INestApplication;
  let db: PrismaService;

  beforeAll(async () => {
    app = await startApp();
    db = app.get(PrismaService);
  });
  afterAll(() => app.close());

  const buy = (who: Person, body: object) => who.send('post', '/purchases', body);
  const bought = async (who: Person, body: object) => (await buy(who, body).expect(201)).body as Purchase;
  const detail = (who: Person, id: string) => who.send('get', `/purchases/${id}`);
  const history = async (who: Person, page = 1) =>
    (await who.send('get', `/purchases?page=${page}`).expect(200)).body as {
      purchases: Purchase[]; hasMore: boolean; monthSummary: { total: number; count: number };
    };
  const addItem = async (who: Person, body: object) =>
    (await who.send('post', '/items', { ...TELUR, ...body }).expect(201)).body.id as string;
  const telur = (who: Person, quantity: number) => addItem(who, { quantity, unit: 'butir', lowThreshold: 2 });
  const item = (id: string) => db.item.findUniqueOrThrow({ where: { id } });
  const entries = (itemId: string) => db.shoppingListEntry.findMany({ where: { itemId } });
  const remove = (who: Person, id: string) => who.send('delete', `/purchases/${id}`);
  const amounts = ({ shares }: Purchase) => Object.fromEntries(shares.map((s) => [s.userId, s.amount]));

  it('S1: galon Rp10.000 untuk bertiga, tercatat lengkap', async () => {
    const { people: [ani, budi, citra] } = await kosMelati(app, 'Ani', 'Budi', 'Citra');
    const body = struk(budi, [ani, budi, citra], [{ name: ' Galon ', price: 10_000 }]);
    const purchase = await bought(ani, body);
    expect(amounts(purchase)).toEqual({ [ani.id]: 3333, [budi.id]: 3334, [citra.id]: 3333 });
    expect(purchase).toMatchObject({
      id: body.id, purchasedAt: body.purchasedAt, total: 10_000,
      payer: { userId: budi.id, name: 'Budi' }, createdBy: { userId: ani.id, name: 'Ani' },
      lines: [{ name: 'Galon', price: 10_000, itemId: null, quantity: null, unit: null, owner: null, isMasked: false }],
    });
    expect((await detail(citra, body.id).expect(200)).body).toMatchObject(purchase);
    expect((await history(citra)).purchases).toMatchObject([purchase]);
  });

  it('T5: telur 0 dibeli 10 menjadi Aman dan entrinya hilang', async () => {
    const { people: [ani] } = await kosMelati(app, 'Ani');
    const itemId = await telur(ani, 0);
    expect(await entries(itemId)).toHaveLength(1);
    const { lines } = await bought(ani, struk(ani, [ani], [{ itemId, price: 28_000, quantity: 10 }]));
    expect(lines).toMatchObject([{ name: 'Telur', itemId, iconKey: 'egg', quantity: 10, unit: 'butir' }]);
    expect(await item(itemId)).toMatchObject({ quantity: 10, status: 'aman' });
    expect(await entries(itemId)).toEqual([]);
    expect(await db.itemStatusLog.count({ where: { itemId, toStatus: 'aman' } })).toBe(1);
  });

  it('T6: beli kurang dari batas, entri tetap ada dan klaimnya dilepas', async () => {
    const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const itemId = await telur(ani, 0);
    const buyOne = () => bought(ani, struk(ani, [ani, budi], [{ itemId, price: 3000, quantity: 1 }]));
    const [entry] = await entries(itemId);
    const claim = () => budi.send('post', `/shopping-list/${entry.id}/claim`).expect(200);
    await claim();
    await buyOne();
    expect(await item(itemId)).toMatchObject({ quantity: 1, status: 'hampir_habis' });
    expect(await entries(itemId)).toMatchObject([{ id: entry.id, claimedBy: null }]);
    // Statusnya tidak berubah lagi, tetapi klaimnya tetap dilepas.
    await claim();
    await buyOne();
    expect(await item(itemId)).toMatchObject({ quantity: 2, status: 'hampir_habis' });
    expect(await entries(itemId)).toMatchObject([{ id: entry.id, claimedBy: null }]);
  });

  it('T7 dan T10: barang tidak dilacak menjadi Aman, entri hilang walaupun statusnya sudah Aman', async () => {
    const { people: [ani] } = await kosMelati(app, 'Ani');
    const sabun = await addItem(ani, { name: 'Sabun Cair', status: 'habis' });
    const tisu = await addItem(ani, { name: 'Tisu Basah', status: 'aman' });
    await ani.send('post', '/shopping-list', { itemId: tisu }).expect(201);
    await bought(ani, struk(ani, [ani], [{ itemId: sabun, price: 12_000 }, { itemId: tisu, price: 5000 }]));
    for (const id of [sabun, tisu]) {
      expect(await item(id)).toMatchObject({ status: 'aman', quantity: null });
      expect(await entries(id)).toEqual([]);
    }
  });

  it('T14: riwayat tetap utuh setelah barangnya dihapus', async () => {
    const { people: [ani] } = await kosMelati(app, 'Ani');
    const itemId = await telur(ani, 0);
    const { id } = await bought(ani, struk(ani, [ani], [{ itemId, price: 28_000, quantity: 10 }]));
    await ani.send('delete', `/items/${itemId}`).expect(204);
    expect((await detail(ani, id).expect(200)).body.lines)
      .toMatchObject([{ name: 'Telur', quantity: 10, unit: 'butir', itemId: null, iconKey: null }]);
  });

  it('T16: entri yang diklaim orang lain tetap bisa dibeli, entri bebas ditutup', async () => {
    const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const entryId = (await ani.send('post', '/shopping-list', { name: 'Lampu' }).expect(201)).body.id as string;
    await ani.send('post', `/shopping-list/${entryId}/claim`).expect(200);
    const lampu = { name: 'Lampu', entryId, price: 25_000 };
    await bought(budi, struk(budi, [ani, budi], [lampu]));
    expect(await db.shoppingListEntry.count({ where: { id: entryId } })).toBe(0);
    // Entrinya sudah tidak ada: diabaikan.
    await bought(ani, struk(ani, [ani, budi], [lampu]));
  });

  it('entryId tidak bisa menghapus entri barang atau entri household lain', async () => {
    const { people: [ani] } = await kosMelati(app, 'Ani');
    const { people: [luar] } = await kosMelati(app, 'Luar');
    const foreign = (await luar.send('post', '/shopping-list', { name: 'Lampu' }).expect(201)).body.id as string;
    const [own] = await entries(await addItem(ani, { status: 'habis' }));
    for (const entryId of [foreign, own.id]) {
      await bought(ani, struk(ani, [ani], [{ name: 'x', entryId, price: 1 }]));
      expect(await db.shoppingListEntry.count({ where: { id: entryId } })).toBe(1);
    }
  });

  it('kiriman ulang dengan ID yang sama, juga yang bersamaan, hanya membuat satu struk', async () => {
    const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const { people: [luar] } = await kosMelati(app, 'Luar');
    const itemId = await telur(ani, 0);
    const body = struk(ani, [ani, budi], [{ itemId, price: 28_000, quantity: 10 }]);
    const results = await Promise.all(Array.from({ length: 5 }, () => buy(ani, body)));
    expect(results.map((r) => r.status)).toEqual([201, 201, 201, 201, 201]);
    expect(results[4].body).toEqual(results[0].body);
    expect(await item(itemId)).toMatchObject({ quantity: 10 });
    expect((await history(ani)).purchases).toHaveLength(1);

    // Tetap berhasil walaupun barangnya sudah dihapus setelah kiriman pertama.
    await ani.send('delete', `/items/${itemId}`).expect(204);
    expect((await bought(ani, body)).total).toBe(28_000);

    expect((await buy(budi, body).expect(409)).body.code).toBe('DUPLICATE_ID');
    const other = { ...struk(luar, [luar], [{ name: 'x', price: 1 }]), id: body.id };
    expect((await buy(luar, other).expect(409)).body.code).toBe('DUPLICATE_ID');
  });

  it('ID yang sama dari dua household bersamaan: satu berhasil, satu DUPLICATE_ID', async () => {
    const { people: [ani] } = await kosMelati(app, 'Ani');
    const { people: [luar] } = await kosMelati(app, 'Luar');
    const id = randomUUID();
    const results = await Promise.all([ani, luar].map((who) =>
      buy(who, { ...struk(who, [who], [{ name: 'x', price: 1 }]), id })));
    expect(results.map((r) => r.status).sort((a, b) => a - b)).toEqual([201, 409]);
    expect(results.find((r) => r.status === 409)?.body.code).toBe('DUPLICATE_ID');
  });

  it('dua pembelian barang yang sama bersamaan menambah stok dua kali', async () => {
    const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const itemId = await telur(ani, 0);
    await Promise.all([ani, budi].map((who) =>
      bought(who, struk(who, [ani, budi], [{ itemId, price: 1000, quantity: 5 }]))));
    expect(await item(itemId)).toMatchObject({ quantity: 10 });
  });

  it('S5, H4, H5: barang pribadi dibebankan ke pemiliknya dan disamarkan di semua jawaban', async () => {
    const { people: [ani, budi, citra] } = await kosMelati(app, 'Ani', 'Budi', 'Citra');
    const sampo = await addItem(ani, { name: 'Sampo Rahasia', iconKey: 'pill', isPersonal: true, quantity: 0, unit: 'botol', lowThreshold: 0 });
    const line = { itemId: sampo, price: 25_000, quantity: 2 };
    const mixed = await bought(ani, struk(budi, [ani, budi], [{ name: 'Galon', price: 20_000 }, line]));
    expect(amounts(mixed)).toEqual({ [ani.id]: 35_000, [budi.id]: 10_000 });
    const secret = await bought(ani, struk(ani, [], [line]));
    expect(amounts(secret)).toEqual({ [ani.id]: 25_000 });

    // Budi yang membayar melihat namanya, tetapi bukan struk yang dibayar Ani sendiri.
    const visible = { name: 'Sampo Rahasia', iconKey: 'pill', quantity: 2, unit: 'botol', isMasked: false, owner: { userId: ani.id } };
    for (const who of [ani, budi]) {
      expect((await detail(who, mixed.id).expect(200)).body.lines[0]).toMatchObject(visible);
    }

    const seen = await history(citra);
    expect(seen.purchases.map((p) => p.id)).toEqual([mixed.id]);
    expect(seen.monthSummary).toEqual({ total: 45_000, count: 1 });
    const masked = {
      id: expect.any(String), name: null, itemId: null, iconKey: null, quantity: null, unit: null,
      price: 25_000, isMasked: true, owner: { userId: ani.id, name: 'Ani', avatarKey: expect.any(String) },
    };
    const opened = (await detail(citra, mixed.id).expect(200)).body as Purchase;
    expect(opened.lines[0]).toEqual(masked);
    expect(seen.purchases[0].lines[0]).toEqual(masked);
    expect(JSON.stringify([seen, opened])).not.toContain('Rahasia');

    for (const who of [budi, citra]) {
      expect((await detail(who, secret.id).expect(404)).body.code).toBe('PURCHASE_NOT_FOUND');
    }
    expect((await history(budi)).monthSummary).toEqual({ total: 45_000, count: 1 });
    expect((await history(ani)).monthSummary).toEqual({ total: 70_000, count: 2 });
  });

  it('barang bersama yang kemudian menjadi pribadi tidak membocorkan ikon barunya', async () => {
    const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const itemId = await addItem(ani, { status: 'habis' });
    const { id } = await bought(ani, struk(ani, [ani, budi], [{ itemId, price: 1000 }]));
    await ani.send('patch', `/items/${itemId}`, { isPersonal: true, name: 'Obat', iconKey: 'pill' }).expect(200);
    expect((await detail(budi, id).expect(200)).body.lines).toMatchObject([{ name: 'Telur', itemId: null, iconKey: null }]);
    expect((await detail(ani, id).expect(200)).body.lines).toMatchObject([{ name: 'Telur', itemId, iconKey: 'pill' }]);
  });

  it('riwayat terbaru dulu, 20 per halaman, total hanya bulan ini menurut WIB', async () => {
    const { people: [ani] } = await kosMelati(app, 'Ani');
    const wib = new Date(Date.now() + 7 * 3_600_000);
    const monthStart = Date.UTC(wib.getUTCFullYear(), wib.getUTCMonth(), 1) - 7 * 3_600_000;
    for (let i = 0; i < 19; i++) await bought(ani, struk(ani, [ani], [{ name: 'x', price: 1000 }]));
    await bought(ani, struk(ani, [ani], [{ name: 'awal bulan', price: 500 }], new Date(monthStart)));
    await bought(ani, struk(ani, [ani], [{ name: 'bulan lalu', price: 7 }], new Date(monthStart - 1)));

    const first = await history(ani);
    expect(first.purchases).toHaveLength(20);
    expect(first.purchases[19].lines[0].name).toBe('awal bulan');
    expect(first.hasMore).toBe(true);
    expect(first.monthSummary).toEqual({ total: 19_500, count: 20 });
    const second = await history(ani, 2);
    expect(second.purchases.map((p) => p.lines[0].name)).toEqual(['bulan lalu']);
    expect(second.hasMore).toBe(false);
    for (const page of ['0', '-1', 'x', '1.5']) {
      expect((await ani.send('get', `/purchases?page=${page}`).expect(400)).body.code).toBe('VALIDATION_ERROR');
    }
  });

  it('isian yang tidak valid ditolak dan tidak mengubah apa pun', async () => {
    const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const { people: [luar] } = await kosMelati(app, 'Luar');
    const itemId = await telur(ani, 9995);
    const sabun = await addItem(ani, { name: 'Sabun Cair', status: 'habis' });
    const pribadi = await addItem(ani, { name: 'Sampo', isPersonal: true, status: 'aman' });
    const milikBudi = await addItem(budi, { name: 'Obat', isPersonal: true, status: 'aman' });
    const x = { name: 'x', price: 1 };
    const ok = struk(ani, [ani, budi], [x]);
    const lines = (...rows: object[]) => ({ ...ok, lines: rows });
    const year = 366 * 24 * 3_600_000;

    const invalid: [object, string][] = [
      [{ ...ok, id: 'x' }, 'id'],
      [{ ...ok, purchasedAt: '2026-12-13' }, 'purchasedAt'],
      [{ ...ok, purchasedAt: new Date(Date.now() + 600_000).toISOString() }, 'purchasedAt'],
      [{ ...ok, purchasedAt: new Date(Date.now() - year - 60_000).toISOString() }, 'purchasedAt'],
      [{ ...ok, participantIds: [] }, 'participantIds'],
      [{ ...ok, participantIds: [ani.id, ani.id] }, 'participantIds'],
      [{ ...lines({ itemId: pribadi, price: 1 }) }, 'participantIds'],
      [lines(), 'lines'],
      [lines(...Array.from({ length: 51 }, () => x)), 'lines'],
      [lines(...Array.from({ length: 11 }, () => ({ name: 'x', price: 100_000_000 }))), 'lines'],
      [lines(x, { ...x, price: -1 }), 'lines.1.price'],
      [lines({ ...x, price: 100_000_001 }), 'lines.0.price'],
      [lines({ ...x, price: 1.5 }), 'lines.0.price'],
      [lines({ name: 'x' }), 'lines.0.price'],
      [lines({ price: 1 }), 'lines.0.name'],
      [lines({ ...x, itemId: sabun }), 'lines.0.name'],
      [lines({ itemId: sabun, price: 1, entryId: randomUUID() }), 'lines.0.entryId'],
      [lines({ itemId: sabun, price: 1 }, { itemId: sabun, price: 1 }), 'lines.1.itemId'],
      [lines({ ...x, quantity: 1 }), 'lines.0.quantity'],
      [lines({ itemId: sabun, price: 1, quantity: 1 }), 'lines.0.quantity'],
      [lines({ itemId, price: 1 }), 'lines.0.quantity'],
      [lines({ itemId, price: 1, quantity: 0 }), 'lines.0.quantity'],
      [lines({ itemId, price: 1, quantity: 5 }), 'lines.0.quantity'],
    ];
    for (const [body, field] of invalid) {
      const res = await buy(ani, body);
      expect([res.status, res.body.code, Object.keys(res.body.details ?? {})]).toEqual([400, 'VALIDATION_ERROR', [field]]);
    }
    for (const id of [milikBudi, randomUUID()]) {
      expect((await buy(ani, lines({ itemId: id, price: 1 })).expect(404)).body.code).toBe('ITEM_NOT_FOUND');
    }
    for (const body of [{ ...ok, payerId: luar.id }, { ...ok, participantIds: [ani.id, luar.id] }]) {
      expect((await buy(ani, body).expect(404)).body.code).toBe('MEMBER_NOT_FOUND');
    }
    expect(await item(itemId)).toMatchObject({ quantity: 9995 });
    expect(await item(sabun)).toMatchObject({ status: 'habis' });
    expect((await history(ani)).purchases).toEqual([]);
  });

  it('T12: stok dikurangi saat pembelian dihapus, paling sedikit 0', async () => {
    const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const itemId = await telur(ani, 2);
    const { id } = await bought(ani, struk(ani, [ani, budi], [{ itemId, price: 28_000, quantity: 10 }]));
    for (let i = 0; i < 5; i++) await budi.send('post', `/items/${itemId}/use`).expect(200);
    expect(await item(itemId)).toMatchObject({ quantity: 7, status: 'aman' });
    await remove(ani, id).expect(204);
    expect(await item(itemId)).toMatchObject({ quantity: 0, status: 'habis' });
    expect(await entries(itemId)).toHaveLength(1);
    expect(await db.purchaseShare.count({ where: { purchaseId: id } })).toBe(0);
    expect((await remove(ani, id).expect(404)).body.code).toBe('PURCHASE_NOT_FOUND');
  });

  it('T13: barang yang tidak dilacak, sekarang atau saat dibeli, tidak berubah', async () => {
    const { people: [ani] } = await kosMelati(app, 'Ani');
    const sabun = await addItem(ani, { name: 'Sabun Cair', status: 'habis' });
    const itemId = await telur(ani, 0);
    const first = await bought(ani, struk(ani, [ani], [{ itemId: sabun, price: 12_000 }]));
    const second = await bought(ani, struk(ani, [ani], [{ itemId, price: 28_000, quantity: 10 }]));
    await ani.send('patch', `/items/${sabun}`, { quantity: 3, unit: 'botol', lowThreshold: 1 }).expect(200);
    await ani.send('patch', `/items/${itemId}`, { quantity: null, unit: null, lowThreshold: null }).expect(200);
    await remove(ani, first.id).expect(204);
    await remove(ani, second.id).expect(204);
    expect(await item(sabun)).toMatchObject({ quantity: 3, status: 'aman' });
    expect(await item(itemId)).toMatchObject({ quantity: null, status: 'aman' });
  });

  it('menghapus pembelian yang sama bersamaan hanya mengurangi stok sekali', async () => {
    const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const itemId = await telur(ani, 20);
    const { id } = await bought(budi, struk(budi, [ani, budi], [{ itemId, price: 1000, quantity: 10 }]));
    const results = await Promise.all([remove(ani, id), remove(budi, id), remove(ani, id)]);
    expect(results.map((r) => r.status).sort((a, b) => a - b)).toEqual([204, 404, 404]);
    expect(await item(itemId)).toMatchObject({ quantity: 20 });
  });

  it('H6: hanya pencatat, pembayar, dan owner yang bisa menghapus', async () => {
    const { people: [ani, budi, citra, dedi] } = await kosMelati(app, 'Ani', 'Budi', 'Citra', 'Dedi');
    const add = () => bought(budi, struk(dedi, [ani, budi, citra], [{ name: 'Galon', price: 10_000 }]));
    const { id } = await add();
    expect((await remove(citra, id).expect(403)).body.code).toBe('FORBIDDEN');
    expect((await detail(citra, id).expect(200)).body).toMatchObject({ canDelete: false, deleteBlockedReason: null });
    for (const who of [ani, budi, dedi]) {
      const purchase = await add();
      expect((await detail(who, purchase.id).expect(200)).body).toMatchObject({ canDelete: true, deleteBlockedReason: null });
      await remove(who, purchase.id).expect(204);
    }
    // Owner pun tidak tahu ada struk yang isinya hanya barang pribadi orang lain.
    const itemId = await addItem(budi, { name: 'Obat', isPersonal: true, status: 'habis' });
    const secret = await bought(budi, struk(budi, [], [{ itemId, price: 1000 }]));
    expect((await remove(ani, secret.id).expect(404)).body.code).toBe('PURCHASE_NOT_FOUND');
  });

  it('B19: tidak bisa dihapus jika pembayar atau penanggungnya mantan anggota', async () => {
    const { people: [ani, budi, citra] } = await kosMelati(app, 'Ani', 'Budi', 'Citra');
    const add = (payer: Person, ...people: Person[]) => bought(ani, struk(payer, people, [{ name: 'Galon', price: 9000 }]));
    const blocked = [await add(ani, ani, citra), await add(citra, ani, budi)];
    const free = await add(ani, ani, budi);
    await db.householdMember.updateMany({ where: { userId: citra.id }, data: { leftAt: new Date() } });
    for (const { id } of blocked) {
      expect((await remove(ani, id).expect(409)).body.code).toBe('PURCHASE_HAS_FORMER_MEMBER');
      expect((await detail(ani, id).expect(200)).body).toMatchObject({ canDelete: false, deleteBlockedReason: expect.stringContaining('mantan anggota') });
    }
    expect((await detail(budi, blocked[0].id).expect(200)).body.deleteBlockedReason).toBeNull();
    await remove(ani, free.id).expect(204);
  });

  it('H1: household lain tidak ditemukan, dan strukku tidak terbuka lewat household orang lain', async () => {
    const { houseId, people: [ani] } = await kosMelati(app, 'Ani');
    const { people: [luar] } = await kosMelati(app, 'Luar');
    const { id } = await bought(ani, struk(ani, [ani], [{ name: 'x', price: 1 }]));
    const path = `/api/v1/households/${houseId}/purchases`;
    for (const res of [
      await http(app).get(path).set(bearer(luar.token)),
      await http(app).get(`${path}/${id}`).set(bearer(luar.token)),
      await http(app).delete(`${path}/${id}`).set(bearer(luar.token)),
      await http(app).post(path).set(bearer(luar.token)).send(struk(luar, [luar], [{ name: 'x', price: 1 }])),
    ]) {
      expect([res.status, res.body.code]).toEqual([404, 'HOUSEHOLD_NOT_FOUND']);
    }
    for (const other of [id, randomUUID(), 'bukan-uuid']) {
      expect((await detail(luar, other).expect(404)).body.code).toBe('PURCHASE_NOT_FOUND');
      expect((await remove(luar, other).expect(404)).body.code).toBe('PURCHASE_NOT_FOUND');
    }
  });

  it('pencatat dan peserta yang keluar selama antre diperiksa ulang di dalam transaksi', async () => {
    const { houseId, people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const body = (who: Person) => struk(who, [ani, budi], [{ name: 'x', price: 1000 }]);
    // Antrean ditahan sampai guard kedua request lewat, lalu Budi dikeluarkan.
    const requests = await db.$transaction(async (tx) => {
      await tx.$queryRaw`SELECT 1 FROM households WHERE id = ${houseId}::uuid FOR UPDATE`;
      const sent = [buy(budi, body(budi)), buy(ani, body(ani))].map((r) => r.then((res) => res));
      for (let waiting = 0; waiting < 2; ) {
        const [{ n }] = await db.$queryRaw<{ n: bigint }[]>`
          SELECT count(*) AS n FROM pg_stat_activity WHERE wait_event_type = 'Lock' AND datname = current_database()
            AND query LIKE '%FROM households%'`;
        waiting = Number(n);
      }
      await tx.householdMember.updateMany({ where: { userId: budi.id }, data: { leftAt: new Date() } });
      return sent;
    }, { timeout: 10_000 }).then((sent) => Promise.all(sent));
    expect(requests.map((r) => r.body.code)).toEqual(['HOUSEHOLD_NOT_FOUND', 'MEMBER_NOT_FOUND']);
    expect(await db.purchase.count({ where: { householdId: houseId } })).toBe(0);
  });
});
