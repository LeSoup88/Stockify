import { randomUUID } from 'node:crypto';
import type { INestApplication } from '@nestjs/common';
import { CATEGORY_IDS } from '../src/catalog/catalog.js';
import { PrismaService } from '../src/prisma/prisma.service.js';
import { bearer, http, kosMelati, type Person, startApp, TELUR } from './helpers.js';

describe('barang', () => {
  let app: INestApplication;
  let db: PrismaService;

  beforeAll(async () => {
    app = await startApp();
    db = app.get(PrismaService);
  });
  afterAll(() => app.close());

  const add = async (who: Person, body: object) =>
    (await who.send('post', '/items', { ...TELUR, ...body }).expect(201)).body;
  const entries = (itemId: string) => db.shoppingListEntry.findMany({ where: { itemId } });
  const logs = (itemId: string) => db.itemStatusLog.count({ where: { itemId } });

  it('kategori yang divalidasi sama dengan isi database', async () => {
    const rows = await db.category.findMany();
    expect(rows.map((c) => c.id).sort((a, b) => a - b)).toEqual(CATEGORY_IDS);
  });

  it('daftar: urut Habis, Hampir Habis, Aman, lalu abjad tanpa membedakan huruf besar', async () => {
    const { people: [ani] } = await kosMelati(app, 'Ani');
    await add(ani, { name: 'Obat', status: 'habis' });
    await add(ani, { name: 'Kopi', status: 'hampir_habis' });
    await add(ani, { name: 'beras', status: 'aman' });
    const { body } = await ani.send('get', '/items').expect(200);
    expect(body.map((i: { name: string }) => i.name)).toEqual([
      'Obat', 'Kopi', 'beras', 'Galon', 'Gas LPG', 'Pasta Gigi', 'Sabun', 'Sampo', 'Tisu', 'Token Listrik',
    ]);
    expect(body[0]).toEqual({
      id: expect.any(String), name: 'Obat', categoryId: 4, categoryName: 'Dapur', iconKey: 'egg',
      isPersonal: false, status: 'habis', quantity: null, unit: null, lowThreshold: null,
      createdBy: ani.id, inShoppingList: true, canEdit: true,
    });
  });

  it('B13: status barang yang dilacak dihitung dari jumlah', async () => {
    const { people: [ani] } = await kosMelati(app, 'Ani');
    for (const [name, quantity, status] of [['A', 0, 'habis'], ['B', 2, 'hampir_habis'], ['C', 3, 'aman']]) {
      const item = await add(ani, { name, quantity, unit: 'butir', lowThreshold: 2 });
      expect(item).toMatchObject({ status, inShoppingList: status !== 'aman' });
    }
  });

  it('isian salah ditolak dengan pesan per field', async () => {
    const { people: [ani] } = await kosMelati(app, 'Ani');
    const bad: [object, string[]][] = [
      [{ name: '  ', status: 'aman' }, ['name']],
      [{ name: 'x'.repeat(61), status: 'aman' }, ['name']],
      [{ status: 'aman', categoryId: 7 }, ['categoryId']],
      [{ status: 'aman', iconKey: 'bom' }, ['iconKey']],
      [{ status: 'kosong' }, ['status']],
      [{}, ['status']],
      [{ quantity: 1 }, ['unit', 'lowThreshold']],
      [{ quantity: 1, unit: 'lusin', lowThreshold: 0 }, ['unit']],
      [{ quantity: -1, unit: 'kg', lowThreshold: 0 }, ['quantity']],
      [{ quantity: 1.5, unit: 'kg', lowThreshold: 10_000 }, ['quantity', 'lowThreshold']],
      [{ quantity: 1, unit: 'kg', lowThreshold: 0, status: 'aman' }, ['status']],
      [{ status: 'aman', isPersonal: 'ya' }, ['isPersonal']],
      [{ status: 'aman', ownerUserId: randomUUID() }, ['ownerUserId']],
    ];
    for (const [body, fields] of bad) {
      const res = await ani.send('post', '/items', { ...TELUR, ...body }).expect(400);
      expect(res.body.code).toBe('VALIDATION_ERROR');
      expect(Object.keys(res.body.details)).toEqual(fields);
    }
  });

  it('nama unik tanpa membedakan huruf; nama barang pribadi orang lain tidak bocor', async () => {
    const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    await add(budi, { name: 'Vitamin', isPersonal: true, status: 'aman' });
    const mine = await add(ani, { name: 'Vitamin', status: 'aman' });
    await add(ani, { name: 'vitamin', isPersonal: true, status: 'aman' });
    for (const [method, path] of [['post', '/items'], ['patch', `/items/${mine.id}`]] as const) {
      const body = method === 'post' ? { ...TELUR, name: 'GALON', status: 'aman' } : { name: 'GALON' };
      const res = await ani.send(method, path, body).expect(409);
      expect(res.body.code).toBe('ITEM_NAME_TAKEN');
    }
  });

  it('H1 dan H2: barang pribadi orang lain dan barang household lain tidak ditemukan', async () => {
    const { houseId, people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const { people: [luar] } = await kosMelati(app, 'Luar');
    const secret = await add(budi, { name: 'Obat Budi', isPersonal: true, status: 'habis' });
    const shared = await add(budi, { status: 'aman' });

    expect((await ani.send('get', '/items')).text).not.toContain('Obat Budi');
    expect((await budi.send('get', '/items')).text).toContain('Obat Budi');
    for (const [who, id] of [[ani, secret.id], [luar, shared.id], [ani, randomUUID()], [ani, 'bukan-uuid']] as const) {
      for (const res of [
        await who.send('patch', `/items/${id}`, { name: 'x' }),
        await who.send('delete', `/items/${id}`),
        await who.send('put', `/items/${id}/status`, { status: 'habis' }),
        await who.send('put', `/items/${id}/quantity`, { quantity: 1 }),
        await who.send('post', `/items/${id}/use`),
      ]) {
        expect(res.status).toBe(404);
        expect(res.body.code).toBe('ITEM_NOT_FOUND');
      }
    }
    const items = `/api/v1/households/${houseId}/items`;
    for (const res of [
      await http(app).get(items).set(bearer(luar.token)),
      await http(app).post(items).set(bearer(luar.token)).send({ ...TELUR, status: 'aman' }),
      await http(app).patch(`${items}/${shared.id}`).set(bearer(luar.token)).send({ name: 'x' }),
      await http(app).delete(`${items}/${shared.id}`).set(bearer(luar.token)),
      await http(app).post(`${items}/${shared.id}/use`).set(bearer(luar.token)),
    ]) {
      expect(res.status).toBe(404);
      expect(res.body.code).toBe('HOUSEHOLD_NOT_FOUND');
    }
  });

  it('H3: hanya penambah atau owner yang bisa mengedit dan menghapus barang bersama', async () => {
    const { people: [ani, budi, citra] } = await kosMelati(app, 'Ani', 'Budi', 'Citra');
    const { id } = await add(citra, { status: 'aman' });
    for (const res of [
      await budi.send('patch', `/items/${id}`, { name: 'x' }),
      await budi.send('delete', `/items/${id}`),
    ]) {
      expect(res.status).toBe(403);
      expect(res.body.code).toBe('FORBIDDEN');
    }
    expect((await citra.send('patch', `/items/${id}`, { name: 'Telur Ayam' }).expect(200)).body.name).toBe('Telur Ayam');
    expect((await ani.send('patch', `/items/${id}`, { categoryId: 6, iconKey: 'package' }).expect(200)).body)
      .toMatchObject({ name: 'Telur Ayam', categoryName: 'Lainnya', iconKey: 'package' });
    await ani.send('delete', `/items/${id}`).expect(204);
    await ani.send('delete', `/items/${id}`).expect(404);
  });

  it('PATCH: mengaktifkan, mengubah, dan mematikan pelacakan', async () => {
    const { people: [ani] } = await kosMelati(app, 'Ani');
    const { id } = await add(ani, { status: 'aman' });
    const patch = (body: object) => ani.send('patch', `/items/${id}`, body);

    expect((await patch({ quantity: 1 }).expect(400)).body.details).toHaveProperty('unit');
    await patch({ quantity: 1, unit: 'butir', lowThreshold: 2, status: 'aman' }).expect(400);
    expect((await patch({ quantity: 1, unit: 'butir', lowThreshold: 2 }).expect(200)).body)
      .toMatchObject({ status: 'hampir_habis', inShoppingList: true });
    // Menurunkan batas saja ikut menghitung ulang status dan mengosongkan daftar.
    expect((await patch({ lowThreshold: 0 }).expect(200)).body)
      .toMatchObject({ status: 'aman', quantity: 1, inShoppingList: false });
    expect((await patch({ status: 'habis' }).expect(409)).body.code).toBe('ITEM_IS_TRACKED');
    expect((await patch({ unit: null }).expect(400)).body.details).toHaveProperty('unit');

    await patch({ lowThreshold: 5 }).expect(200);
    expect((await patch({ quantity: null, unit: null, lowThreshold: null }).expect(200)).body)
      .toMatchObject({ status: 'hampir_habis', quantity: null, unit: null, lowThreshold: null, inShoppingList: true });
    expect((await patch({ status: 'aman' }).expect(200)).body).toMatchObject({ status: 'aman', inShoppingList: false });
    await patch({ name: null }).expect(400);
    expect(await logs(id)).toBe(4);
  });

  it('PATCH: bersama ke pribadi hanya oleh penambahnya, klaim orang lain dilepas', async () => {
    const { people: [ani, budi, citra] } = await kosMelati(app, 'Ani', 'Budi', 'Citra');
    const { id } = await add(budi, { status: 'habis' });
    await db.shoppingListEntry.updateMany({ where: { itemId: id }, data: { claimedBy: citra.id } });

    // Ani owner, tetapi bukan penambahnya. Mengirim nilai yang sama bukan perubahan.
    expect((await ani.send('patch', `/items/${id}`, { isPersonal: true }).expect(403)).body.code).toBe('FORBIDDEN');
    await ani.send('patch', `/items/${id}`, { isPersonal: false }).expect(200);

    const { body } = await budi.send('patch', `/items/${id}`, { isPersonal: true }).expect(200);
    expect(body).toMatchObject({ isPersonal: true, inShoppingList: true });
    expect(await entries(id)).toMatchObject([{ claimedBy: null }]);
    await ani.send('patch', `/items/${id}`, { isPersonal: false }).expect(404);

    await budi.send('patch', `/items/${id}`, { isPersonal: false }).expect(200);
    expect((await ani.send('get', '/items')).body.map((i: { id: string }) => i.id)).toContain(id);
  });

  it('PATCH: klaim sendiri tetap saat barang dijadikan pribadi', async () => {
    const { people: [ani] } = await kosMelati(app, 'Ani');
    const { id } = await add(ani, { status: 'habis' });
    await db.shoppingListEntry.updateMany({ where: { itemId: id }, data: { claimedBy: ani.id } });
    await ani.send('patch', `/items/${id}`, { isPersonal: true }).expect(200);
    expect(await entries(id)).toMatchObject([{ claimedBy: ani.id }]);
  });

  it('gagal di tengah membatalkan semuanya: barang, log, dan entri', async () => {
    const { people: [ani] } = await kosMelati(app, 'Ani');
    const { id } = await add(ani, { status: 'aman' });
    await ani.send('patch', `/items/${id}`, { name: 'Galon', status: 'habis' }).expect(409);
    expect(await db.item.findUnique({ where: { id } })).toMatchObject({ name: 'Telur', status: 'aman' });
    expect(await logs(id)).toBe(0);
    expect(await entries(id)).toHaveLength(0);
  });
});
