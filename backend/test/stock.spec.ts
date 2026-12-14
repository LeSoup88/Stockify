import type { INestApplication } from '@nestjs/common';
import { PrismaService } from '../src/prisma/prisma.service.js';
import { kosMelati, type Person, startApp, TELUR } from './helpers.js';

describe('stok', () => {
  let app: INestApplication;
  let db: PrismaService;

  beforeAll(async () => {
    app = await startApp();
    db = app.get(PrismaService);
  });
  afterAll(() => app.close());

  const telur = async (who: Person, quantity: number) =>
    (await who.send('post', '/items', { ...TELUR, quantity, unit: 'butir', lowThreshold: 2 }).expect(201)).body.id as string;
  const sabun = async (who: Person) =>
    (await who.send('post', '/items', { ...TELUR, name: 'Sabun Cair', status: 'aman' }).expect(201)).body.id as string;
  const entries = (itemId: string) => db.shoppingListEntry.findMany({ where: { itemId } });
  const logs = (itemId: string) =>
    db.itemStatusLog.findMany({ where: { itemId }, orderBy: { createdAt: 'asc' } });
  const use = (who: Person, id: string) => who.send('post', `/items/${id}/use`);
  const setStatus = (who: Person, id: string, status: string) => who.send('put', `/items/${id}/status`, { status });
  const setQuantity = (who: Person, id: string, quantity: unknown) => who.send('put', `/items/${id}/quantity`, { quantity });

  it('T1, T2, T3: telur 3 dengan batas 2 dipakai sampai habis', async () => {
    const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const id = await telur(ani, 3);

    expect((await use(budi, id).expect(200)).body).toMatchObject({ quantity: 2, status: 'hampir_habis', inShoppingList: true });
    const [entry] = await entries(id);
    expect(entry).toMatchObject({ createdBy: budi.id, claimedBy: null, name: null });
    expect(await logs(id)).toMatchObject([{ userId: budi.id, fromStatus: 'aman', toStatus: 'hampir_habis' }]);

    expect((await use(ani, id).expect(200)).body).toMatchObject({ quantity: 1, status: 'hampir_habis' });
    expect(await entries(id)).toEqual([entry]);
    expect(await logs(id)).toHaveLength(1);

    expect((await use(ani, id).expect(200)).body).toMatchObject({ quantity: 0, status: 'habis' });
    expect((await use(ani, id).expect(409)).body.code).toBe('OUT_OF_STOCK');
    expect(await db.item.findUnique({ where: { id } })).toMatchObject({ quantity: 0, status: 'habis' });
    expect(await entries(id)).toEqual([entry]);
    expect(await logs(id)).toHaveLength(2);
  });

  it('T4: dua orang menekan "-1 Pakai" bersamaan', async () => {
    const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const id = await telur(ani, 5);
    const results = await Promise.all([use(ani, id), use(budi, id)]);
    expect(results.map((r) => r.status)).toEqual([200, 200]);
    expect(await db.item.findUnique({ where: { id } })).toMatchObject({ quantity: 3, status: 'aman' });
  });

  it('banyak "-1 Pakai" bersamaan tidak pernah di bawah nol, log dan entri tidak dobel', async () => {
    const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const id = await telur(ani, 3);
    const results = await Promise.all(Array.from({ length: 8 }, (_, i) => use(i % 2 ? ani : budi, id)));
    expect(results.filter((r) => r.status === 200)).toHaveLength(3);
    expect(results.filter((r) => r.body.code === 'OUT_OF_STOCK')).toHaveLength(5);
    expect(await db.item.findUnique({ where: { id } })).toMatchObject({ quantity: 0 });
    expect(await logs(id)).toHaveLength(2);
    expect(await entries(id)).toHaveLength(1);
  });

  it('dua perubahan status bersamaan membuat satu entri saja (B5)', async () => {
    const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const id = await sabun(ani);
    const results = await Promise.all([setStatus(ani, id, 'habis'), setStatus(budi, id, 'hampir_habis')]);
    expect(results.map((r) => r.status)).toEqual([200, 200]);
    expect(await entries(id)).toHaveLength(1);
    // Log berantai: akhir yang pertama = awal yang kedua = bukan Aman.
    const [first, second] = await logs(id);
    expect(first.fromStatus).toBe('aman');
    expect(second.fromStatus).toBe(first.toStatus);
    expect((await db.item.findUniqueOrThrow({ where: { id } })).status).toBe(second.toStatus);
  });

  it('T8: barang Habis yang diklaim lalu dikoreksi menjadi Aman', async () => {
    const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const { body } = await ani.send('get', '/items');
    const galon = body.find((i: { name: string }) => i.name === 'Galon').id as string;
    await use(ani, galon).expect(200);
    await db.shoppingListEntry.updateMany({ where: { itemId: galon }, data: { claimedBy: budi.id } });
    expect((await setQuantity(budi, galon, 2).expect(200)).body).toMatchObject({ status: 'aman', inShoppingList: false });
    expect(await entries(galon)).toHaveLength(0);
  });

  it('T9: entri yang dihapus muncul lagi saat status memburuk', async () => {
    const { people: [ani] } = await kosMelati(app, 'Ani');
    const id = await sabun(ani);
    await setStatus(ani, id, 'hampir_habis').expect(200);
    await db.shoppingListEntry.deleteMany({ where: { itemId: id } });
    await setStatus(ani, id, 'hampir_habis').expect(200);
    expect(await entries(id)).toHaveLength(0);
    await setStatus(ani, id, 'habis').expect(200);
    expect(await entries(id)).toHaveLength(1);
  });

  it('T11: status barang yang dilacak tidak bisa diubah manual, dan sebaliknya', async () => {
    const { people: [ani] } = await kosMelati(app, 'Ani');
    const [telurId, sabunId] = [await telur(ani, 3), await sabun(ani)];
    expect((await setStatus(ani, telurId, 'habis').expect(409)).body.code).toBe('ITEM_IS_TRACKED');
    expect((await setQuantity(ani, sabunId, 1).expect(409)).body.code).toBe('ITEM_NOT_TRACKED');
    expect((await use(ani, sabunId).expect(409)).body.code).toBe('ITEM_NOT_TRACKED');
    for (const quantity of [-1, 1.5, 10_000, '3', null, undefined]) {
      expect((await setQuantity(ani, telurId, quantity).expect(400)).body.code).toBe('VALIDATION_ERROR');
    }
    await setStatus(ani, sabunId, 'penuh').expect(400);
    await setQuantity(ani, telurId, 9999).expect(200);
  });

  it('H3: anggota biasa boleh mengubah jumlah dan status barang milik orang lain', async () => {
    const { people: [, budi, citra] } = await kosMelati(app, 'Ani', 'Budi', 'Citra');
    const [telurId, sabunId] = [await telur(citra, 5), await sabun(citra)];
    expect((await setQuantity(budi, telurId, 1).expect(200)).body).toMatchObject({ status: 'hampir_habis', canEdit: false });
    await setStatus(budi, sabunId, 'habis').expect(200);
  });
});
