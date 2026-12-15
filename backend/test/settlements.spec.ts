import { randomUUID } from 'node:crypto';
import type { INestApplication } from '@nestjs/common';
import { PrismaService } from '../src/prisma/prisma.service.js';
import { bearer, http, kosMelati, type Person, startApp, struk } from './helpers.js';

describe('pelunasan', () => {
  let app: INestApplication;
  let db: PrismaService;

  beforeAll(async () => {
    app = await startApp();
    db = app.get(PrismaService);
  });
  afterAll(() => app.close());

  /** Rumah Ani dan Budi (owner Citra), Ani berutang `debt` ke Budi. */
  const house = async (debt = 10_000) => {
    const { houseId, people: [citra, ani, budi] } = await kosMelati(app, 'Citra', 'Ani', 'Budi');
    const body = struk(budi, [ani], [{ name: 'Gas', price: debt }]);
    await budi.send('post', '/purchases', body).expect(201);
    return { houseId, citra, ani, budi, purchaseId: body.id };
  };

  /** Pengajuan dikirim sebagai multipart, seperti dari aplikasi. */
  const propose = (houseId: string, from: Person, to: Person, amount: number | string, id = randomUUID()) =>
    http(app)
      .post(`/api/v1/households/${houseId}/settlements`)
      .set(bearer(from.token))
      .field('id', id)
      .field('toUserId', to.id)
      .field('amount', String(amount));
  const proposed = async (houseId: string, from: Person, to: Person, amount: number) =>
    (await propose(houseId, from, to, amount).expect(201)).body as { id: string; status: string };
  const confirm = (who: Person, id: string) => who.send('post', `/settlements/${id}/confirm`);
  const reject = (who: Person, id: string, reason?: string) => who.send('post', `/settlements/${id}/reject`, { reason });
  const cancel = (who: Person, id: string) => who.send('delete', `/settlements/${id}`);
  const balance = async (who: Person, other: Person) =>
    ((await who.send('get', `/balances/${other.id}`).expect(200)).body as { balance: number }).balance;
  const pending = async (who: Person) => ((await who.send('get', '/balances').expect(200)).body as { pending: object[] }).pending;

  it('L2 dan L3: pengajuan belum mengubah saldo, konfirmasi melunasinya', async () => {
    const { houseId, ani, budi } = await house();
    const s = await proposed(houseId, ani, budi, 10_000);
    expect(s).toMatchObject({ status: 'pending', fromUserId: ani.id, toUserId: budi.id, amount: 10_000 });
    expect(await balance(ani, budi)).toBe(-10_000);
    expect(await pending(budi)).toMatchObject([{ id: s.id, amount: 10_000 }]);

    expect((await confirm(budi, s.id).expect(200)).body).toMatchObject({ status: 'confirmed', respondedAt: expect.any(String) });
    expect([await balance(ani, budi), await balance(budi, ani)]).toEqual([0, 0]);
    expect(await pending(ani)).toEqual([]);
    expect((await confirm(budi, s.id).expect(409)).body.code).toBe('SETTLEMENT_NOT_PENDING');
  });

  it('L4: ditolak dengan alasan, saldo tetap, lalu boleh mengajukan lagi', async () => {
    const { houseId, ani, budi } = await house();
    const s = await proposed(houseId, ani, budi, 10_000);
    for (const reason of [undefined, '', '   ', 'x'.repeat(201)]) {
      expect((await reject(budi, s.id, reason).expect(400)).body.code).toBe('VALIDATION_ERROR');
    }
    expect((await reject(budi, s.id, '  Transfer belum masuk ').expect(200)).body).toMatchObject({
      status: 'rejected', rejectReason: 'Transfer belum masuk',
    });
    expect(await balance(ani, budi)).toBe(-10_000);
    await proposed(houseId, ani, budi, 10_000);
  });

  it('L5 dan L6: cicilan, dan nominal di atas sisa utang ditolak', async () => {
    const { houseId, ani, budi } = await house();
    const res = await propose(houseId, ani, budi, 10_001).expect(409);
    expect(res.body).toMatchObject({ code: 'SETTLEMENT_EXCEEDS_DEBT', details: { max: 10_000 } });
    expect(res.body.message).toContain('Rp10.000');

    await confirm(budi, (await proposed(houseId, ani, budi, 4000)).id).expect(200);
    expect(await balance(ani, budi)).toBe(-6000);
    expect((await propose(houseId, ani, budi, 6001).expect(409)).body.details).toEqual({ max: 6000 });
    // Yang berpiutang tidak bisa "membayar" ke yang berutang.
    expect((await propose(houseId, budi, ani, 1).expect(409)).body.details).toEqual({ max: 0 });
  });

  it('L7: hanya satu pengajuan menunggu per arah', async () => {
    const { houseId, ani, budi } = await house();
    const first = await proposed(houseId, ani, budi, 3000);
    expect((await propose(houseId, ani, budi, 3000).expect(409)).body.code).toBe('PENDING_SETTLEMENT_EXISTS');
    await cancel(ani, first.id).expect(204);
    await proposed(houseId, ani, budi, 3000);
  });

  it('pembatalan: hanya oleh pembayar, hanya selagi menunggu, dan catatannya hilang', async () => {
    const { houseId, ani, budi } = await house();
    const s = await proposed(houseId, ani, budi, 3000);
    expect((await cancel(budi, s.id).expect(403)).body.code).toBe('FORBIDDEN');
    expect((await confirm(ani, s.id).expect(403)).body.code).toBe('FORBIDDEN');
    expect((await reject(ani, s.id, 'x').expect(403)).body.code).toBe('FORBIDDEN');
    await cancel(ani, s.id).expect(204);
    expect(await db.settlement.count({ where: { id: s.id } })).toBe(0);
    expect((await cancel(ani, s.id).expect(404)).body.code).toBe('SETTLEMENT_NOT_FOUND');

    const done = await proposed(houseId, ani, budi, 3000);
    await confirm(budi, done.id).expect(200);
    expect((await cancel(ani, done.id).expect(409)).body.code).toBe('SETTLEMENT_NOT_PENDING');
    expect((await reject(budi, done.id, 'x').expect(409)).body.code).toBe('SETTLEMENT_NOT_PENDING');
  });

  it('L9: batal tepat saat dikonfirmasi, hanya satu yang berhasil', async () => {
    for (let round = 0; round < 5; round++) {
      const { houseId, ani, budi } = await house();
      const s = await proposed(houseId, ani, budi, 10_000);
      const [confirmed, cancelled] = await Promise.all([confirm(budi, s.id), cancel(ani, s.id)]);
      expect([confirmed.status, cancelled.status].sort((a, b) => a - b)).toEqual([200, 409]);
      expect(await balance(ani, budi)).toBe(confirmed.status === 200 ? 0 : -10_000);
      expect(await db.settlement.count({ where: { id: s.id } })).toBe(confirmed.status === 200 ? 1 : 0);
    }
  });

  it('konfirmasi dan tolak bersamaan, hanya satu yang berhasil', async () => {
    const { houseId, ani, budi } = await house();
    const s = await proposed(houseId, ani, budi, 10_000);
    const results = await Promise.all([confirm(budi, s.id), reject(budi, s.id, 'x'), confirm(budi, s.id)]);
    expect(results.map((r) => r.status).sort((a, b) => a - b)).toEqual([200, 409, 409]);
  });

  it('L10: utang yang sudah lunas berbalik arah saat pembeliannya dihapus', async () => {
    const { houseId, ani, budi, purchaseId } = await house(15_000);
    await confirm(budi, (await proposed(houseId, ani, budi, 15_000)).id).expect(200);
    await budi.send('delete', `/purchases/${purchaseId}`).expect(204);
    expect(await balance(budi, ani)).toBe(-15_000);
  });

  it('L11: konfirmasi tetap diterima walaupun pembeliannya sudah dihapus', async () => {
    const { houseId, ani, budi, purchaseId } = await house(15_000);
    const s = await proposed(houseId, ani, budi, 15_000);
    await budi.send('delete', `/purchases/${purchaseId}`).expect(204);
    await confirm(budi, s.id).expect(200);
    expect(await balance(budi, ani)).toBe(-15_000);
  });

  it('L13 untuk pelunasan: orang ketiga, termasuk owner, tidak tahu pelunasan itu ada', async () => {
    const { houseId, citra, ani, budi } = await house();
    const s = await proposed(houseId, ani, budi, 3000);
    for (const res of [await confirm(citra, s.id), await reject(citra, s.id, 'x'), await cancel(citra, s.id)]) {
      expect(res.status).toBe(404);
      expect(res.body.code).toBe('SETTLEMENT_NOT_FOUND');
    }
    for (const id of [randomUUID(), 'x']) {
      expect((await confirm(budi, id).expect(404)).body.code).toBe('SETTLEMENT_NOT_FOUND');
    }
  });

  it('H1: pengguna luar dan pelunasan household lain', async () => {
    const { houseId, ani, budi } = await house();
    const s = await proposed(houseId, ani, budi, 3000);
    const { people: [luar] } = await kosMelati(app, 'Luar');
    expect((await propose(houseId, luar, budi, 1).expect(404)).body.code).toBe('HOUSEHOLD_NOT_FOUND');
    for (const action of ['confirm', 'reject']) {
      const res = await http(app).post(`/api/v1/households/${houseId}/settlements/${s.id}/${action}`).set(bearer(luar.token)).send({ reason: 'x' });
      expect([res.status, res.body.code]).toEqual([404, 'HOUSEHOLD_NOT_FOUND']);
    }
    // Orang luar memakai alamat household-nya sendiri dengan ID pelunasan ini.
    expect((await confirm(luar, s.id).expect(404)).body.code).toBe('SETTLEMENT_NOT_FOUND');
  });

  it('M1/M2: kiriman ulang dengan ID yang sama, juga yang bersamaan, hanya membuat satu pengajuan', async () => {
    const { houseId, ani, budi } = await house();
    const id = randomUUID();
    const results = await Promise.all(Array.from({ length: 5 }, () => propose(houseId, ani, budi, 4000, id)));
    expect(results.map((r) => r.status)).toEqual([201, 201, 201, 201, 201]);
    expect(results[4].body).toEqual(results[0].body);
    expect(await db.settlement.count({ where: { householdId: houseId } })).toBe(1);

    // Tetap dijawab sama setelah dikonfirmasi, walaupun nominalnya kini melebihi sisa utang.
    await confirm(budi, id).expect(200);
    expect((await propose(houseId, ani, budi, 9999, id).expect(201)).body).toMatchObject({ amount: 4000, status: 'confirmed' });
    expect((await propose(houseId, budi, ani, 1, id).expect(409)).body.code).toBe('DUPLICATE_ID');
  });

  it('ID yang sama dari household lain, juga bersamaan: DUPLICATE_ID', async () => {
    const a = await house();
    const b = await house();
    const id = randomUUID();
    const results = await Promise.all([propose(a.houseId, a.ani, a.budi, 1, id), propose(b.houseId, b.ani, b.budi, 1, id)]);
    expect(results.map((r) => r.status).sort((a, b) => a - b)).toEqual([201, 409]);
    expect(results.find((r) => r.status === 409)?.body.code).toBe('DUPLICATE_ID');
  });

  it('isian multipart dan JSON divalidasi sama', async () => {
    const { houseId, ani, budi } = await house();
    for (const amount of ['abc', '0', '1.5', '-1', '', '1e3']) {
      const res = await propose(houseId, ani, budi, amount).expect(400);
      expect(res.body.details).toHaveProperty('amount');
    }
    const json = { id: randomUUID(), toUserId: budi.id, amount: 1000 };
    await ani.send('post', '/settlements', json).expect(201);
    const extra = await propose(houseId, ani, budi, 1).field('status', 'confirmed').expect(400);
    expect(extra.body.details).toHaveProperty('status');
    // Bukti transfer baru diterima di tahap 7.
    const file = await http(app).post(`/api/v1/households/${houseId}/settlements`).set(bearer(ani.token))
      .field('id', randomUUID()).field('toUserId', budi.id).field('amount', '1')
      .attach('proof', Buffer.from('x'), 'bukti.jpg');
    expect(file.status).toBe(400);
  });

  it('penerima yang keluar selama antre diperiksa ulang di dalam transaksi', async () => {
    const { houseId, ani, budi } = await house();
    const s = await proposed(houseId, ani, budi, 3000);
    // Antrean ditahan sampai guard request lewat, lalu Budi dikeluarkan.
    const { sent } = await db.$transaction(async (tx) => {
      await tx.$queryRaw`SELECT 1 FROM households WHERE id = ${houseId}::uuid FOR UPDATE`;
      const sent = confirm(budi, s.id).then((r) => r);
      for (let waiting = 0; waiting < 1; ) {
        const [{ n }] = await db.$queryRaw<{ n: bigint }[]>`
          SELECT count(*) AS n FROM pg_stat_activity WHERE wait_event_type = 'Lock' AND datname = current_database()
            AND query LIKE '%FROM households%'`;
        waiting = Number(n);
      }
      await tx.householdMember.updateMany({ where: { userId: budi.id }, data: { leftAt: new Date() } });
      return { sent }; // Dibungkus, supaya transaksi tidak ikut menunggu request-nya.
    }, { timeout: 10_000 });
    expect((await sent).body.code).toBe('HOUSEHOLD_NOT_FOUND');
    expect((await db.settlement.findUniqueOrThrow({ where: { id: s.id } })).status).toBe('pending');
  }, 20_000);

  describe('catat penerimaan', () => {
    const cash = (to: Person, from: Person, amount: number, id = randomUUID()) =>
      to.send('post', '/settlements/cash', { id, fromUserId: from.id, amount });

    it('langsung dikonfirmasi dan mengurangi saldo, maksimal sisa piutang', async () => {
      const { ani, budi } = await house();
      const res = await cash(budi, ani, 4000).expect(201);
      expect(res.body).toMatchObject({ status: 'confirmed', fromUserId: ani.id, toUserId: budi.id, respondedAt: expect.any(String) });
      expect(await balance(budi, ani)).toBe(6000);
      expect((await cash(budi, ani, 6001).expect(409)).body).toMatchObject({ code: 'SETTLEMENT_EXCEEDS_DEBT', details: { max: 6000 } });
      // Yang berutang tidak bisa mencatat penerimaan dari yang berpiutang.
      expect((await cash(ani, budi, 1).expect(409)).body.details).toEqual({ max: 0 });
      for (const amount of [0, 1.5, '1000']) {
        expect((await budi.send('post', '/settlements/cash', { id: randomUUID(), fromUserId: ani.id, amount }).expect(400)).body.details).toHaveProperty('amount');
      }
    });

    it('L8: pengajuan menunggu dari orang yang sama harus ditanggapi dulu', async () => {
      const { houseId, citra, ani, budi } = await house();
      await citra.send('post', '/purchases', struk(budi, [citra], [{ name: 'x', price: 5000 }])).expect(201);
      const s = await proposed(houseId, ani, budi, 3000);
      expect((await cash(budi, ani, 1000).expect(409)).body.code).toBe('PENDING_SETTLEMENT_EXISTS');
      // Pengajuan orang lain tidak menghalangi.
      await cash(budi, citra, 1000).expect(201);
      await reject(budi, s.id, 'Belum masuk').expect(200);
      await cash(budi, ani, 1000).expect(201);
    });

    it('L12: catat penerimaan yang sama terkirim dua kali bersamaan, hanya satu tercatat', async () => {
      const { houseId, ani, budi } = await house();
      const id = randomUUID();
      const results = await Promise.all([cash(budi, ani, 10_000, id), cash(budi, ani, 10_000, id)]);
      expect(results.map((r) => r.status)).toEqual([201, 201]);
      expect(results[1].body).toEqual(results[0].body);
      expect(await db.settlement.count({ where: { householdId: houseId } })).toBe(1);
      expect(await balance(budi, ani)).toBe(0);
      // Kiriman ulang setelah lunas tetap dijawab sama, bukan SETTLEMENT_EXCEEDS_DEBT.
      await cash(budi, ani, 10_000, id).expect(201);
      expect((await cash(ani, budi, 1, id).expect(409)).body.code).toBe('DUPLICATE_ID');
    });

    it('H1: pengguna luar', async () => {
      const { houseId, ani } = await house();
      const { people: [luar] } = await kosMelati(app, 'Luar');
      const res = await http(app).post(`/api/v1/households/${houseId}/settlements/cash`).set(bearer(luar.token))
        .send({ id: randomUUID(), fromUserId: ani.id, amount: 1 });
      expect([res.status, res.body.code]).toEqual([404, 'HOUSEHOLD_NOT_FOUND']);
    });
  });
});
