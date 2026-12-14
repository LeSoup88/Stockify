import { randomUUID } from 'node:crypto';
import type { INestApplication } from '@nestjs/common';
import { PrismaService } from '../src/prisma/prisma.service.js';
import { bearer, http, kosMelati, type Person, startApp, struk, TELUR } from './helpers.js';

type Balances = {
  receivable: number; debt: number; pending: object[];
  people: { userId: string; name: string; balance: number; isActive: boolean }[];
};
type Detail = { balance: number; history: { type: string; id: string; amount: number; status?: string; lines?: object[] }[] };

describe('saldo', () => {
  let app: INestApplication;
  let db: PrismaService;

  beforeAll(async () => {
    app = await startApp();
    db = app.get(PrismaService);
  });
  afterAll(() => app.close());

  const buy = async (who: Person, payer: Person, people: Person[], lines: object[]) => {
    const body = struk(payer, people, lines);
    await who.send('post', '/purchases', body).expect(201);
    return body.id;
  };
  const balances = async (who: Person) => (await who.send('get', '/balances').expect(200)).body as Balances;
  const balance = async (who: Person, other: Person) =>
    (await balances(who)).people.find((p) => p.userId === other.id)?.balance;
  const detail = async (who: Person, other: Person) =>
    (await who.send('get', `/balances/${other.id}`).expect(200)).body as Detail;
  const settle = (householdId: string, from: Person, to: Person, amount: number, status: 'pending' | 'confirmed' | 'rejected') =>
    db.settlement.create({ data: { id: randomUUID(), householdId, fromUserId: from.id, toUserId: to.id, createdBy: from.id, amount, status } });

  it('S1: galon Rp10.000 dibayar Budi untuk bertiga', async () => {
    const { people: [ani, budi, citra] } = await kosMelati(app, 'Ani', 'Budi', 'Citra');
    await buy(budi, budi, [ani, budi, citra], [{ name: 'Galon', price: 10_000 }]);
    expect(await balances(budi)).toMatchObject({
      receivable: 6666, debt: 0, pending: [],
      people: [{ name: 'Ani', balance: 3333, isActive: true }, { name: 'Citra', balance: 3333 }],
    });
    expect(await balances(ani)).toMatchObject({
      receivable: 0, debt: 3333, people: [{ name: 'Budi', balance: -3333 }, { name: 'Citra', balance: 0 }],
    });
  });

  it('L1: utang dua arah saling mengurangi, dan hilang saat pembelian dihapus', async () => {
    const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const id = await buy(ani, budi, [ani], [{ name: 'Gas', price: 15_000 }]);
    await buy(ani, ani, [budi], [{ name: 'Galon', price: 5000 }]);
    expect([await balance(ani, budi), await balance(budi, ani)]).toEqual([-10_000, 10_000]);

    const seen = await detail(ani, budi);
    expect(seen.balance).toBe(-10_000);
    expect(seen.history.map((h) => h.amount)).toEqual([5000, -15_000]);

    await ani.send('delete', `/purchases/${id}`).expect(204);
    expect([await balance(ani, budi), await balance(budi, ani)]).toEqual([5000, -5000]);
  });

  it('S5 dan S6: barang pribadi yang dititip menjadi utang, yang dibayar sendiri tidak', async () => {
    const { people: [ani, budi] } = await kosMelati(app, 'Ani', 'Budi');
    const itemId = (await ani.send('post', '/items', { ...TELUR, name: 'Sampo', isPersonal: true, status: 'aman' }).expect(201)).body.id;
    await buy(ani, ani, [], [{ itemId, price: 25_000 }]);
    expect(await balance(ani, budi)).toBe(0);
    await buy(ani, budi, [ani, budi], [{ name: 'Galon', price: 20_000 }, { itemId, price: 25_000 }]);
    expect(await balance(ani, budi)).toBe(-35_000);
  });

  it('hanya pelunasan yang dikonfirmasi mengubah saldo; pengajuan menunggu ikut tampil', async () => {
    const { houseId, people: [ani, budi, citra] } = await kosMelati(app, 'Ani', 'Budi', 'Citra');
    await buy(budi, budi, [ani, citra], [{ name: 'Gas', price: 30_000 }]);
    await settle(houseId, ani, budi, 4000, 'confirmed');
    await settle(houseId, ani, budi, 9000, 'rejected');
    const pending = await settle(houseId, ani, budi, 11_000, 'pending');
    expect([await balance(ani, budi), await balance(budi, ani), await balance(budi, citra)]).toEqual([-11_000, 11_000, 15_000]);
    for (const who of [ani, budi]) {
      expect((await balances(who)).pending).toMatchObject([{ id: pending.id, fromUserId: ani.id, toUserId: budi.id, amount: 11_000 }]);
    }
    expect((await balances(citra)).pending).toEqual([]);

    const seen = await detail(budi, ani);
    expect(seen.history.map((h) => [h.type, h.status, h.amount])).toEqual(
      expect.arrayContaining([['settlement', 'confirmed', -4000], ['settlement', 'rejected', -9000], ['settlement', 'pending', -11_000], ['purchase', undefined, 15_000]]),
    );
    const counted = seen.history.filter((h) => h.type === 'purchase' || h.status === 'confirmed');
    expect(counted.reduce((sum, h) => sum + h.amount, 0)).toBe(seen.balance);
  });

  it('saldo semua orang selalu berjumlah nol setelah pembelian acak', async () => {
    const { people } = await kosMelati(app, 'Ani', 'Budi', 'Citra', 'Dedi');
    const pick = () => people[Math.floor(Math.random() * people.length)];
    for (let i = 0; i < 12; i++) {
      const group = people.filter(() => Math.random() < 0.5);
      await buy(pick(), pick(), group.length > 0 ? group : [pick()], [{ name: 'x', price: Math.floor(Math.random() * 100_000) }]);
    }
    const all = await Promise.all(people.map(balances));
    expect(all.reduce((sum, b) => sum + b.receivable - b.debt, 0)).toBe(0);
    for (const [i, me] of people.entries()) {
      for (const [j, other] of people.entries()) {
        if (i === j) continue;
        const mine = all[i].people.find((p) => p.userId === other.id)!.balance;
        const theirs = all[j].people.find((p) => p.userId === me.id)!.balance;
        expect(mine + theirs).toBe(0);
        const { balance: shown, history } = await detail(me, other);
        expect([shown, history.reduce((sum, h) => sum + h.amount, 0)]).toEqual([mine, mine]);
      }
    }
  });

  it('H4: nama barang pribadi orang ketiga disamarkan di riwayat berdua', async () => {
    const { people: [ani, budi, citra] } = await kosMelati(app, 'Ani', 'Budi', 'Citra');
    const itemId = (await ani.send('post', '/items', { ...TELUR, name: 'Sampo Rahasia', isPersonal: true, status: 'aman' }).expect(201)).body.id;
    await buy(ani, budi, [ani, citra], [{ name: 'Galon', price: 20_000 }, { itemId, price: 25_000 }]);
    const seen = await detail(citra, budi);
    expect(seen.history[0].lines).toMatchObject([{ name: null, isMasked: true, owner: { name: 'Ani' } }, { name: 'Galon' }]);
    expect(JSON.stringify(seen)).not.toContain('Rahasia');
    expect((await detail(budi, ani)).history[0].lines).toMatchObject([{ name: 'Sampo Rahasia' }, { name: 'Galon' }]);
    // Citra dan Ani tidak saling berutang, jadi tidak ada riwayat berdua.
    expect(await detail(citra, ani)).toMatchObject({ balance: 0, history: [] });
  });

  it('mantan anggota tampil selama belum lunas, dan tab Saldo solo mengikutinya', async () => {
    const { houseId, people: [ani, budi, citra] } = await kosMelati(app, 'Ani', 'Budi', 'Citra');
    const showBalances = async () =>
      (await http(app).get('/api/v1/me').set(bearer(ani.token)).expect(200)).body.activeHousehold.showBalances as boolean;
    await buy(ani, ani, [ani, budi], [{ name: 'Galon', price: 20_000 }]);
    expect(await showBalances()).toBe(true);
    await db.householdMember.updateMany({ where: { userId: { in: [budi.id, citra.id] } }, data: { leftAt: new Date() } });
    expect((await balances(ani)).people).toMatchObject([{ name: 'Budi', balance: 10_000, isActive: false }]);
    expect(await showBalances()).toBe(true);

    await settle(houseId, budi, ani, 10_000, 'confirmed');
    expect((await balances(ani)).people).toEqual([]);
    expect(await showBalances()).toBe(false);
    await settle(houseId, budi, ani, 1, 'pending');
    expect(await showBalances()).toBe(true);
  });

  it('H1: pengguna luar, diri sendiri, dan ID asal', async () => {
    const { houseId, people: [ani] } = await kosMelati(app, 'Ani');
    const { people: [luar] } = await kosMelati(app, 'Luar');
    const path = `/api/v1/households/${houseId}/balances`;
    for (const url of [path, `${path}/${ani.id}`]) {
      const res = await http(app).get(url).set(bearer(luar.token)).expect(404);
      expect(res.body.code).toBe('HOUSEHOLD_NOT_FOUND');
    }
    for (const id of [ani.id, luar.id, randomUUID(), 'x']) {
      expect((await ani.send('get', `/balances/${id}`).expect(404)).body.code).toBe('MEMBER_NOT_FOUND');
    }
  });
});
