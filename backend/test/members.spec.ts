import type { INestApplication } from '@nestjs/common';
import { openMatter } from '../src/balances/open-balances.js';
import { PrismaService } from '../src/prisma/prisma.service.js';
import { bearer, http, kosMelati, type Person, queued, register, startApp, struk, TELUR } from './helpers.js';

describe('keluar dan kelola anggota', () => {
  let app: INestApplication;
  let db: PrismaService;

  beforeAll(async () => {
    app = await startApp();
    db = app.get(PrismaService);
  });
  afterAll(() => app.close());

  const leave = (who: Person) => who.send('post', '/leave');
  const kick = (owner: Person, userId: string) => owner.send('delete', `/members/${userId}`);
  const transfer = (owner: Person, userId: string) => owner.send('post', '/transfer-owner', { userId });
  const destroy = (owner: Person) => owner.send('delete', '');
  const gas = (payer: Person, people: Person[], price = 10_000) => struk(payer, people, [{ name: 'Gas', price }]);
  const buy = (who: Person, payer: Person, people: Person[], price?: number) =>
    who.send('post', '/purchases', gas(payer, people, price)).expect(201);
  const propose = async (from: Person, to: Person, amount: number) =>
    (await from.send('post', '/settlements', { id: crypto.randomUUID(), toUserId: to.id, amount }).expect(201)).body.id as string;
  const pay = async (from: Person, to: Person, amount: number) =>
    to.send('post', `/settlements/${await propose(from, to, amount)}/confirm`).expect(200);
  const members = async (who: Person) =>
    (await who.send('get', '').expect(200)).body as { inviteCode: string; members: { userId: string; role: string }[] };
  const owners = (householdId: string) =>
    db.householdMember.findMany({ where: { householdId, role: 'owner', leftAt: null } });
  const code = (res: { status: number; body: { code?: string } }) => res.body.code ?? res.status;

  it('K1: yang berutang, berpiutang, atau punya pengajuan menunggu tidak bisa keluar', async () => {
    const { people: [ani, budi, citra] } = await kosMelati(app, 'Ani', 'Budi', 'Citra');
    await buy(budi, citra, [budi]);
    for (const who of [budi, citra]) expect(code(await leave(who).expect(409))).toBe('BALANCE_NOT_ZERO');
    const id = await propose(budi, citra, 10_000);
    // Utangnya dihapus bersama struknya, jadi yang tersisa hanya pengajuan.
    const { purchases } = (await ani.send('get', '/purchases').expect(200)).body;
    await ani.send('delete', `/purchases/${purchases[0].id}`).expect(204);
    for (const who of [budi, citra]) expect(code(await leave(who).expect(409))).toBe('PENDING_SETTLEMENT_EXISTS');
    await budi.send('delete', `/settlements/${id}`).expect(204);
    await leave(budi).expect(204);
    expect((await members(ani)).members.map((m) => m.userId)).toEqual([ani.id, citra.id]);
  });

  it('keluar sendiri: riwayat tetap ada, barang pribadi hilang, klaim lepas, kode tetap', async () => {
    const { houseId, people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const { inviteCode } = await members(ani);
    await buy(budi, budi, [ani, budi]);
    await pay(ani, budi, 5000);
    await leave(budi).expect(204);
    expect(await db.purchase.count({ where: { householdId: houseId } })).toBe(1);
    expect(await db.householdMember.findFirst({ where: { userId: budi.id } })).toMatchObject({ leftAt: expect.any(Date) });
    expect((await members(ani)).inviteCode).toBe(inviteCode);
    expect(code(await leave(budi).expect(404))).toBe('HOUSEHOLD_NOT_FOUND');
  });

  it('K2: owner harus menyerahkan peran dulu', async () => {
    const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    expect(code(await leave(ani).expect(409))).toBe('OWNER_MUST_TRANSFER');
    await transfer(ani, budi.id).expect(204);
    await leave(ani).expect(204);
  });

  it('K3: keluarkan anggota yang masih berutang', async () => {
    const { houseId, people: [ani, budi, citra] } = await kosMelati(app, 'Ani', 'Budi', 'Citra');
    const before = await members(ani);
    await buy(budi, budi, [citra]);
    const add = async (who: Person, body: object) => (await who.send('post', '/items', body).expect(201)).body.id as string;
    const secret = await add(citra, { ...TELUR, name: 'Sampo Citra', isPersonal: true, status: 'habis' });
    const shared = await add(citra, { ...TELUR, status: 'habis' });
    const other = await add(budi, { ...TELUR, name: 'Obat Budi', isPersonal: true, status: 'aman' });
    const entry = await db.shoppingListEntry.findFirstOrThrow({ where: { itemId: shared } });
    await citra.send('post', `/shopping-list/${entry.id}/claim`).expect(200);

    await kick(ani, citra.id).expect(204);
    expect(await db.item.findMany({ where: { id: { in: [secret, shared, other] } }, select: { id: true } }))
      .toEqual(expect.arrayContaining([{ id: shared }, { id: other }]));
    expect(await db.item.count({ where: { id: secret } })).toBe(0);
    expect(await db.shoppingListEntry.findMany({ where: { householdId: houseId } }))
      .toMatchObject([{ id: entry.id, claimedBy: null }]);
    // Barang bersama yang ia tambahkan kini dikelola owner.
    await ani.send('delete', `/items/${shared}`).expect(204);
    const after = await members(ani);
    expect(after.members.map((m) => m.userId)).toEqual([ani.id, budi.id]);
    expect(after.inviteCode).not.toBe(before.inviteCode);
  });

  it('keluarkan: hanya owner, bukan diri sendiri, dan hanya anggota aktif', async () => {
    const { people: [ani, budi, citra] } = await kosMelati(app, 'Ani', 'Budi', 'Citra');
    const luar = await register(app, 'Luar');
    expect(code(await kick(budi, citra.id).expect(403))).toBe('FORBIDDEN');
    expect(code(await kick(ani, ani.id).expect(409))).toBe('CANNOT_REMOVE_SELF');
    for (const id of [luar.user.id, 'bukan-uuid']) expect(code(await kick(ani, id).expect(404))).toBe('MEMBER_NOT_FOUND');
    const { inviteCode } = await members(ani);
    await kick(ani, citra.id).expect(204);
    expect(code(await kick(ani, citra.id).expect(404))).toBe('MEMBER_NOT_FOUND');
    for (const path of [`/members/${ani.id}`, '']) {
      const res = await http(app).delete(`/api/v1/households/${crypto.randomUUID()}${path}`).set(bearer(luar.token));
      expect(code(res)).toBe('HOUSEHOLD_NOT_FOUND');
    }
    expect((await members(ani)).inviteCode).not.toBe(inviteCode);
  });

  it('K7 dan B21: household tidak bisa dihapus selama ada saldo, termasuk antar mantan anggota', async () => {
    const { houseId, people: [ani, budi, citra] } = await kosMelati(app, 'Ani', 'Budi', 'Citra');
    await buy(budi, budi, [citra]);
    for (const who of [budi, citra]) await kick(ani, who.id).expect(204);
    expect(code(await destroy(ani).expect(409))).toBe('BALANCE_NOT_ZERO');
    // Ani anggota terakhir dan saldonya sendiri nol, tetapi keluar berarti menghapus household.
    expect(code(await leave(ani).expect(409))).toBe('BALANCE_NOT_ZERO');

    const settlement = (status: 'pending' | 'confirmed', amount: number) => db.settlement.create({
      data: { id: crypto.randomUUID(), householdId: houseId, fromUserId: citra.id, toUserId: budi.id, amount, status, createdBy: citra.id },
    });
    await settlement('confirmed', 10_000);
    const { id } = await settlement('pending', 1);
    expect(code(await destroy(ani).expect(409))).toBe('PENDING_SETTLEMENT_EXISTS');
    await db.settlement.delete({ where: { id } });
    await destroy(ani).expect(204);
    expect(await db.household.count({ where: { id: houseId } })).toBe(0);
  });

  it('hapus household hanya oleh owner, dan anggota lain ikut bebas', async () => {
    const { houseId, people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    expect(code(await destroy(budi).expect(403))).toBe('FORBIDDEN');
    await destroy(ani).expect(204);
    expect(code(await budi.send('get', '').expect(404))).toBe('HOUSEHOLD_NOT_FOUND');
    expect(await db.householdMember.count({ where: { householdId: houseId } })).toBe(0);
    await http(app).post('/api/v1/households').set(bearer(budi.token)).send({ name: 'Baru' }).expect(201);
  });

  it('K8: kode lama ditolak, kode baru diterima, saldo lama masih ada', async () => {
    const { houseId, people: [ani, budi, citra] } = await kosMelati(app, 'Ani', 'Budi', 'Citra');
    const before = await members(ani);
    await buy(budi, budi, [citra]);
    await kick(ani, citra.id).expect(204);
    const join = (inviteCode: string) =>
      http(app).post('/api/v1/households/join').set(bearer(citra.token)).send({ inviteCode });
    expect(code(await join(before.inviteCode).expect(404))).toBe('INVALID_INVITE_CODE');
    await join((await members(ani)).inviteCode).expect(200);
    expect(await db.householdMember.count({ where: { householdId: houseId, userId: citra.id } })).toBe(2);
    expect((await citra.send('get', '/balances').expect(200)).body).toMatchObject({ debt: 10_000 });
    expect(code(await leave(citra).expect(409))).toBe('BALANCE_NOT_ZERO');
    await pay(citra, budi, 10_000);
    await leave(citra).expect(204);
  });

  it('K10: anggota terakhir keluar, household beserta isinya terhapus', async () => {
    const { houseId, people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    await ani.send('post', '/items', { ...TELUR, status: 'habis' }).expect(201);
    await buy(ani, ani, [ani, budi]);
    await pay(budi, ani, 5000);
    await leave(budi).expect(204);
    await leave(ani).expect(204);
    const where = { householdId: houseId };
    expect(await Promise.all([
      db.household.count({ where: { id: houseId } }), db.householdMember.count({ where }), db.item.count({ where }),
      db.shoppingListEntry.count({ where }), db.purchase.count({ where }), db.settlement.count({ where }),
    ])).toEqual([0, 0, 0, 0, 0, 0]);
    const me = await http(app).get('/api/v1/me').set(bearer(ani.token)).expect(200);
    expect(me.body.activeHousehold).toBeNull();
  });

  describe('K12: keluar tepat saat pembelian dicatat', () => {
    it.each([
      ['keluar lebih dulu', true, [204, 'MEMBER_NOT_FOUND']],
      ['pembelian lebih dulu', false, ['BALANCE_NOT_ZERO', 201]],
    ])('%s dalam antrean', async (_, leaveFirst, expected) => {
      const { houseId, people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
      const out = () => leave(budi);
      const bill = () => ani.send('post', '/purchases', gas(ani, [ani, budi]));
      const results = await queued(db, houseId, leaveFirst ? [out, bill] : [bill, out]);
      expect((leaveFirst ? results : results.toReversed()).map(code)).toEqual(expected);
    });

    it('dikirim bersamaan berkali-kali: Budi tidak pernah keluar dengan utang', async () => {
      const { houseId, people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
      for (let round = 0; round < 10; round++) {
        const [out, bill] = await Promise.all([leave(budi), ani.send('post', '/purchases', gas(ani, [ani, budi]))]);
        expect([[204, 'MEMBER_NOT_FOUND'], ['BALANCE_NOT_ZERO', 201]]).toContainEqual([code(out), code(bill)]);
        if (out.status === 204) {
          expect(await openMatter(db, houseId, budi.id)).toBeNull();
          const { inviteCode } = await members(ani);
          await db.rateLimit.deleteMany({ where: { key: `invite:${budi.id}` } });
          await http(app).post('/api/v1/households/join').set(bearer(budi.token)).send({ inviteCode }).expect(200);
        } else await pay(budi, ani, 5000);
      }
    }, 30_000);
  });

  it('yang keluar selama antre tidak meninggalkan barang pribadi atau klaim', async () => {
    const { houseId, people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const entry = (await ani.send('post', '/shopping-list', { name: 'Lampu' }).expect(201)).body.id as string;
    const results = await queued(db, houseId, [
      () => kick(ani, budi.id),
      () => budi.send('post', '/items', { ...TELUR, isPersonal: true, status: 'aman' }),
      () => budi.send('post', `/shopping-list/${entry}/claim`),
    ]);
    expect(results.map(code)).toEqual([204, 'HOUSEHOLD_NOT_FOUND', 'HOUSEHOLD_NOT_FOUND']);
    expect(await db.item.count({ where: { ownerUserId: budi.id } })).toBe(0);
    expect(await db.shoppingListEntry.count({ where: { claimedBy: budi.id } })).toBe(0);
  });

  describe('K13: selalu tepat satu owner', () => {
    it('serah owner ke Budi', async () => {
      const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
      const luar = await register(app, 'Luar');
      expect(code(await transfer(budi, budi.id).expect(403))).toBe('FORBIDDEN');
      for (const id of [ani.id, luar.user.id]) expect(code(await transfer(ani, id).expect(404))).toBe('MEMBER_NOT_FOUND');
      expect(code(await transfer(ani, 'x').expect(400))).toBe('VALIDATION_ERROR');
      await transfer(ani, budi.id).expect(204);
      expect((await members(budi)).members).toMatchObject([
        { userId: ani.id, role: 'member' },
        { userId: budi.id, role: 'owner' },
      ]);
      expect(code(await kick(ani, budi.id).expect(403))).toBe('FORBIDDEN');
    });

    it.each<[string, (ani: Person, budi: Person, citra: Person) => ReturnType<typeof leave>, string]>([
      ['serah owner ke orang lain', (ani, _, citra) => transfer(ani, citra.id), 'FORBIDDEN'],
      ['keluarkan owner baru', (ani, budi) => kick(ani, budi.id), 'FORBIDDEN'],
      ['hapus household', (ani) => destroy(ani), 'FORBIDDEN'],
      ['ganti nama', (ani) => ani.send('patch', '', { name: 'Punya Ani' }), 'FORBIDDEN'],
      ['reset kode', (ani) => ani.send('post', '/invite-code'), 'FORBIDDEN'],
      ['owner baru keluar', (_, budi) => leave(budi), 'OWNER_MUST_TRANSFER'],
    ])('serah owner bersamaan dengan %s: yang kedua memakai peran terbaru', async (_, second, expected) => {
      const { houseId, people: [ani, budi, citra] } = await kosMelati(app, 'Ani', 'Budi', 'Citra');
      const results = await queued(db, houseId, [() => transfer(ani, budi.id), () => second(ani, budi, citra)]);
      expect(results.map(code)).toEqual([204, expected]);
      expect(await owners(houseId)).toMatchObject([{ userId: budi.id }]);
    });

    it('calon owner keluar lebih dulu: peran tidak berpindah', async () => {
      const { houseId, people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
      const results = await queued(db, houseId, [() => leave(budi), () => transfer(ani, budi.id)]);
      expect(results.map(code)).toEqual([204, 'MEMBER_NOT_FOUND']);
      expect(await owners(houseId)).toMatchObject([{ userId: ani.id }]);
    });

    it('household dihapus saat orang lain bergabung: kodenya tidak berlaku lagi', async () => {
      const { houseId, people: [ani] } = await kosMelati(app, 'Ani');
      const { inviteCode } = await members(ani);
      const budi = await register(app, 'Budi');
      const results = await queued(db, houseId, [
        () => leave(ani),
        () => http(app).post('/api/v1/households/join').set(bearer(budi.token)).send({ inviteCode }),
      ]);
      expect(results.map(code)).toEqual([204, 'INVALID_INVITE_CODE']);
    });
  });
});
