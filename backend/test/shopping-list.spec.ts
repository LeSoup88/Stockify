import { randomUUID } from 'node:crypto';
import type { INestApplication } from '@nestjs/common';
import { PrismaService } from '../src/prisma/prisma.service.js';
import { bearer, http, kosMelati, type Person, startApp, TELUR } from './helpers.js';

type EntryView = { id: string; name: string; item: { id: string } | null; claimedBy: unknown; canDelete: boolean };

describe('shopping list', () => {
  let app: INestApplication;
  let db: PrismaService;

  beforeAll(async () => {
    app = await startApp();
    db = app.get(PrismaService);
  });
  afterAll(() => app.close());

  const list = async (who: Person) => (await who.send('get', '/shopping-list').expect(200)).body as EntryView[];
  const add = (who: Person, body: object) => who.send('post', '/shopping-list', body);
  const addItem = async (who: Person, body: object) =>
    (await who.send('post', '/items', { ...TELUR, ...body }).expect(201)).body.id as string;
  const claim = (who: Person, id: string) => who.send('post', `/shopping-list/${id}/claim`);
  const unclaim = (who: Person, id: string) => who.send('delete', `/shopping-list/${id}/claim`);
  const remove = (who: Person, id: string) => who.send('delete', `/shopping-list/${id}`);

  it('T1: "-1 Pakai" oleh Ani memunculkan telur di daftar Budi', async () => {
    const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const id = await addItem(ani, { quantity: 3, unit: 'butir', lowThreshold: 2 });
    expect(await list(budi)).toEqual([]);
    await ani.send('post', `/items/${id}/use`).expect(200);
    expect(await list(budi)).toEqual([
      {
        id: expect.any(String), name: 'Telur', claimedBy: null, canDelete: false,
        item: { id, iconKey: 'egg', status: 'hampir_habis', isPersonal: false },
      },
    ]);
    // Nama dibaca dari barang, jadi ikut berubah.
    await ani.send('patch', `/items/${id}`, { name: 'Telur Ayam' }).expect(200);
    expect((await list(budi))[0].name).toBe('Telur Ayam');
  });

  it('menambah barang yang masih Aman dan entri bebas', async () => {
    const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const itemId = await addItem(ani, { status: 'aman' });
    await add(budi, { itemId }).expect(201);
    expect((await add(ani, { itemId }).expect(409)).body.code).toBe('ENTRY_ALREADY_EXISTS');
    expect((await add(ani, { name: ' Lampu kamar mandi ' }).expect(201)).body)
      .toMatchObject({ name: 'Lampu kamar mandi', item: null, canDelete: true });
    expect((await list(budi)).map((e) => [e.name, e.canDelete])).toEqual([['Telur', true], ['Lampu kamar mandi', false]]);
    // Menjadi Habis tidak membuat entri kedua.
    await ani.send('put', `/items/${itemId}/status`, { status: 'habis' }).expect(200);
    expect(await list(budi)).toHaveLength(2);

    for (const body of [{}, { itemId, name: 'x' }, { name: ' ' }, { name: 'x'.repeat(61) }, { itemId: 'x' }, { itemId: null }]) {
      expect((await add(ani, body).expect(400)).body.code).toBe('VALIDATION_ERROR');
    }
  });

  it('menambah barang yang sama bersamaan hanya berhasil satu', async () => {
    const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const itemId = await addItem(ani, { status: 'aman' });
    const results = await Promise.all([add(ani, { itemId }), add(budi, { itemId })]);
    expect(results.map((r) => r.status).sort((a, b) => a - b)).toEqual([201, 409]);
  });

  it('T15: Ani dan Budi mengklaim bersamaan', async () => {
    const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const { id } = (await add(ani, { name: 'Lampu' })).body;
    const results = await Promise.all([claim(ani, id), claim(budi, id)]);
    const won = results.findIndex((r) => r.status === 200);
    const winner = [ani, budi][won];
    const lost = results[1 - won];
    expect(lost.status).toBe(409);
    expect(lost.body.code).toBe('ALREADY_CLAIMED');
    expect(lost.body.details.claimedBy).toEqual({
      userId: winner.id, name: won === 0 ? 'Ani' : 'Budi', avatarKey: expect.any(String),
    });
    expect((await list(ani))[0].claimedBy).toEqual(lost.body.details.claimedBy);
  });

  it('klaim hanya bisa dilepas pengklaimnya, dan aman jika terkirim dua kali', async () => {
    const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const { id } = (await add(ani, { name: 'Lampu' })).body;
    await claim(budi, id).expect(200);
    expect((await claim(budi, id).expect(200)).body.claimedBy.userId).toBe(budi.id);
    expect((await unclaim(ani, id).expect(403)).body.code).toBe('FORBIDDEN');
    expect((await unclaim(budi, id).expect(200)).body.claimedBy).toBeNull();
    await unclaim(budi, id).expect(200);
    await claim(ani, id).expect(200);
  });

  it('T8 dan T9 lewat API', async () => {
    const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const itemId = await addItem(ani, { status: 'hampir_habis' });
    const status = (value: string) => ani.send('put', `/items/${itemId}/status`, { status: value }).expect(200);

    await claim(budi, (await list(budi))[0].id).expect(200);
    await status('aman');
    expect(await list(ani)).toEqual([]);

    await status('hampir_habis');
    await remove(ani, (await list(ani))[0].id).expect(204);
    await status('habis');
    expect(await list(ani)).toHaveLength(1);
  });

  it('hapus entri: penambah atau owner saja', async () => {
    const { people: [ani, budi, citra] } = await kosMelati(app, 'Ani', 'Budi', 'Citra');
    const [a, b] = [(await add(budi, { name: 'A' })).body.id, (await add(budi, { name: 'B' })).body.id];
    expect((await remove(citra, a).expect(403)).body.code).toBe('FORBIDDEN');
    await remove(budi, a).expect(204);
    await remove(ani, b).expect(204);
    expect((await remove(ani, b).expect(404)).body.code).toBe('ENTRY_NOT_FOUND');
  });

  it('H1 dan H2: entri barang pribadi dan entri household lain tidak ditemukan', async () => {
    const { houseId, people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const { people: [luar] } = await kosMelati(app, 'Luar');
    const secretItem = await addItem(budi, { name: 'Obat Budi', isPersonal: true, status: 'habis' });
    const secret = (await list(budi))[0];
    expect(secret.item?.id).toBe(secretItem);
    const free = (await add(ani, { name: 'Lampu' })).body.id as string;

    expect((await list(ani)).map((e) => e.name)).toEqual(['Lampu']);
    for (const [who, id] of [[ani, secret.id], [luar, free], [ani, randomUUID()], [ani, 'bukan-uuid']] as const) {
      for (const res of [await claim(who, id), await unclaim(who, id), await remove(who, id)]) {
        expect(res.status).toBe(404);
        expect(res.body.code).toBe('ENTRY_NOT_FOUND');
      }
    }
    // Barang pribadi yang sudah punya entri tidak boleh ketahuan lewat ENTRY_ALREADY_EXISTS.
    for (const who of [ani, luar]) {
      expect((await add(who, { itemId: secretItem }).expect(404)).body.code).toBe('ITEM_NOT_FOUND');
    }
    const path = `/api/v1/households/${houseId}/shopping-list`;
    for (const res of [
      await http(app).get(path).set(bearer(luar.token)),
      await http(app).post(path).set(bearer(luar.token)).send({ name: 'x' }),
      await http(app).post(`${path}/${free}/claim`).set(bearer(luar.token)),
      await http(app).delete(`${path}/${free}`).set(bearer(luar.token)),
    ]) {
      expect(res.status).toBe(404);
      expect(res.body.code).toBe('HOUSEHOLD_NOT_FOUND');
    }
  });

  it('barang bersama yang menjadi pribadi hilang dari daftar orang lain; pemiliknya boleh menghapus', async () => {
    const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const itemId = await addItem(budi, { status: 'aman' });
    const { id } = (await add(ani, { itemId })).body;
    await claim(ani, id).expect(200);
    await budi.send('patch', `/items/${itemId}`, { isPersonal: true }).expect(200);
    expect(await list(ani)).toEqual([]);
    expect(await list(budi)).toMatchObject([{ id, claimedBy: null, canDelete: true }]);
    await remove(budi, id).expect(204);
    expect(await db.item.count({ where: { id: itemId } })).toBe(1);
  });
});
