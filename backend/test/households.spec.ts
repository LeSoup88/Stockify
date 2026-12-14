import { randomUUID } from 'node:crypto';
import type { INestApplication } from '@nestjs/common';
import { SUGGESTIONS, TEMPLATE_ITEMS } from '../src/catalog/catalog.js';
import { PrismaService } from '../src/prisma/prisma.service.js';
import { bearer, http, register, startApp } from './helpers.js';

describe('household', () => {
  let app: INestApplication;
  let db: PrismaService;

  beforeAll(async () => {
    app = await startApp();
    db = app.get(PrismaService);
  });
  afterAll(() => app.close());

  type Session = Awaited<ReturnType<typeof register>>;
  const post = (who: Session, path: string, body: object = {}) =>
    http(app).post(`/api/v1${path}`).set(bearer(who.token)).send(body);
  const get = (who: Session, path: string) =>
    http(app).get(`/api/v1${path}`).set(bearer(who.token));
  const join = (who: Session, inviteCode: string) =>
    post(who, '/households/join', { inviteCode });

  async function newHousehold() {
    const ani = await register(app, 'Ani');
    const { body } = await post(ani, '/households', { name: ' Kos Melati ' }).expect(201);
    return { ani, house: body as { id: string; inviteCode: string; name: string; members: unknown[] } };
  }

  it('membuat household: pembuat jadi owner, template barang ada', async () => {
    const { ani, house } = await newHousehold();
    expect(house.name).toBe('Kos Melati');
    expect(house.inviteCode).toMatch(/^[A-HJ-NP-Z2-9]{6}$/);
    expect(house.members).toMatchObject([{ userId: ani.user.id, name: 'Ani', role: 'owner' }]);

    const items = await db.item.findMany({ where: { householdId: house.id } });
    expect(items.map((i) => i.name).sort((a, b) => a.localeCompare(b))).toEqual(TEMPLATE_ITEMS.map((i) => i.name).sort((a, b) => a.localeCompare(b)));
    expect(items.every((i) => i.status === 'aman' && i.ownerUserId === null)).toBe(true);
    expect(items.find((i) => i.name === 'Tisu')).toMatchObject({ quantity: 2, unit: 'bungkus', lowThreshold: 1 });
    expect(items.find((i) => i.name === 'Sabun')).toMatchObject({ quantity: null, unit: null });

    const me = await get(ani, '/me').expect(200);
    expect(me.body.activeHousehold).toEqual({ id: house.id, name: 'Kos Melati', role: 'owner', memberCount: 1, showBalances: false });
  });

  it('dua akun berada di satu household lewat kode, huruf kecil diterima', async () => {
    const { ani, house } = await newHousehold();
    const budi = await register(app, 'Budi');
    const res = await join(budi, ` ${house.inviteCode.toLowerCase()} `).expect(200);
    expect(res.body.id).toBe(house.id);
    expect(res.body.members).toMatchObject([
      { userId: ani.user.id, role: 'owner' },
      { userId: budi.user.id, role: 'member' },
    ]);
    const seen = await get(budi, `/households/${house.id}`).expect(200);
    expect(seen.body).toEqual(res.body);
    expect((await get(budi, '/me')).body.activeHousehold.memberCount).toBe(2);
  });

  it('K9: yang sudah punya household ditolak, tanpa memakai jatah percobaan', async () => {
    const { ani, house } = await newHousehold();
    for (let i = 0; i < 12; i++) {
      const res = await join(ani, house.inviteCode).expect(409);
      expect(res.body.code).toBe('ALREADY_IN_HOUSEHOLD');
    }
    const create = await post(ani, '/households', { name: 'Kedua' }).expect(409);
    expect(create.body.code).toBe('ALREADY_IN_HOUSEHOLD');
  });

  it('membuat dua household bersamaan hanya berhasil satu', async () => {
    const ani = await register(app);
    const results = await Promise.all([
      post(ani, '/households', { name: 'A' }),
      post(ani, '/households', { name: 'B' }),
    ]);
    expect(results.map((r) => r.status).sort((a, b) => a - b)).toEqual([201, 409]);
    expect(await db.householdMember.count({ where: { userId: ani.user.id } })).toBe(1);
  });

  it('kode salah dan batas 10 percobaan per jam per akun', async () => {
    const { house } = await newHousehold();
    const citra = await register(app, 'Citra');
    for (let i = 0; i < 10; i++) {
      const res = await join(citra, 'ZZZZZZ').expect(404);
      expect(res.body.code).toBe('INVALID_INVITE_CODE');
    }
    const res = await join(citra, house.inviteCode).expect(429);
    expect(res.body.code).toBe('TOO_MANY_ATTEMPTS');
    expect(res.body.details.retryAfterSeconds).toBeGreaterThan(3500);
    // Akun lain tidak ikut kena.
    await join(await register(app), house.inviteCode).expect(200);
  });

  it('percobaan kode bersamaan tidak bisa melewati batas', async () => {
    const citra = await register(app);
    const results = await Promise.all(Array.from({ length: 15 }, () => join(citra, 'ZZZZZZ')));
    expect(results.filter((r) => r.status === 404)).toHaveLength(10);
    expect(results.filter((r) => r.status === 429)).toHaveLength(5);
  });

  it('K11: anggota ke-21 ditolak, juga saat bergabung bersamaan', async () => {
    const { house } = await newHousehold();
    // 18 anggota tambahan lewat database, jadi total 19.
    for (let i = 0; i < 18; i++) {
      const user = await db.user.create({
        data: { name: 'Isi', email: `${randomUUID()}@example.com`, passwordHash: 'x', avatarKey: 'cat' },
      });
      await db.householdMember.create({
        data: { householdId: house.id, userId: user.id, role: 'member' },
      });
    }
    const [dodi, eka] = [await register(app), await register(app)];
    const results = await Promise.all([join(dodi, house.inviteCode), join(eka, house.inviteCode)]);
    expect(results.map((r) => r.status).sort((a, b) => a - b)).toEqual([200, 409]);
    expect(results.find((r) => r.status === 409)!.body.code).toBe('HOUSEHOLD_FULL');
    expect(await db.householdMember.count({ where: { householdId: house.id, leftAt: null } })).toBe(20);
  });

  it('H1: orang luar dan mantan anggota tidak melihat household', async () => {
    const { ani, house } = await newHousehold();
    const luar = await register(app, 'Luar');
    for (const res of [
      await get(luar, `/households/${house.id}`),
      await http(app).patch(`/api/v1/households/${house.id}`).set(bearer(luar.token)).send({ name: 'x' }),
      await post(luar, `/households/${house.id}/invite-code`),
      await get(ani, `/households/${randomUUID()}`),
      await get(ani, '/households/bukan-uuid'),
    ]) {
      expect(res.status).toBe(404);
      expect(res.body.code).toBe('HOUSEHOLD_NOT_FOUND');
    }
    await db.householdMember.updateMany({
      where: { userId: ani.user.id },
      data: { leftAt: new Date() },
    });
    await get(ani, `/households/${house.id}`).expect(404);
  });

  it('owner bisa mengganti nama dan kode; member tidak', async () => {
    const { ani, house } = await newHousehold();
    const budi = await register(app);
    await join(budi, house.inviteCode).expect(200);
    const rename = (who: Session, name: string) =>
      http(app).patch(`/api/v1/households/${house.id}`).set(bearer(who.token)).send({ name });

    expect((await rename(budi, 'x').expect(403)).body.code).toBe('FORBIDDEN');
    await post(budi, `/households/${house.id}/invite-code`).expect(403);
    await rename(ani, '  ').expect(400);
    expect((await rename(ani, 'Kos Mawar').expect(200)).body.name).toBe('Kos Mawar');

    const { inviteCode } = (await post(ani, `/households/${house.id}/invite-code`).expect(200)).body;
    expect(inviteCode).not.toBe(house.inviteCode);
    const citra = await register(app);
    await join(citra, house.inviteCode).expect(404);
    await join(citra, inviteCode).expect(200);
  });

  it('GET /catalog butuh login dan daftarnya konsisten', async () => {
    await http(app).get('/api/v1/catalog').expect(401);
    const { body } = await get(await register(app), '/catalog').expect(200);
    expect(body.categories).toHaveLength(6);
    expect(body.units).toHaveLength(9);
    expect(body.avatars).toHaveLength(8);
    for (const item of SUGGESTIONS) {
      expect(body.icons).toContain(item.iconKey);
      expect(body.units).toContain(item.unit);
    }
  });
});
