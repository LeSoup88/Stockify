import { randomUUID } from 'node:crypto';
import { Logger, type INestApplication } from '@nestjs/common';
import { PrismaService } from '../src/prisma/prisma.service.js';
import { StorageService } from '../src/storage/storage.service.js';
import { bearer, FakeStorage, http, kosMelati, type Person, startApp, struk } from './helpers.js';

const PNG = Buffer.concat([Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]), Buffer.alloc(32, 1)]);
const JPG = Buffer.concat([Buffer.from([0xff, 0xd8, 0xff, 0xe0]), Buffer.alloc(32, 2)]);
const WEBP = Buffer.concat([Buffer.from('RIFF'), Buffer.from([1, 0, 0, 0]), Buffer.from('WEBP'), Buffer.alloc(16)]);

describe('bukti transfer', () => {
  let app: INestApplication & { storage: FakeStorage };
  let db: PrismaService;
  let storage: FakeStorage;

  beforeAll(async () => {
    storage = new FakeStorage();
    app = await startApp(storage);
    db = app.get(PrismaService);
  });
  afterAll(() => app.close());
  beforeEach(() => {
    storage.failUpload = storage.failRemove = storage.failSign = false;
  });

  const house = async (debt = 10_000) => {
    const { houseId, people: [citra, ani, budi] } = await kosMelati(app, 'Citra', 'Ani', 'Budi');
    await budi.send('post', '/purchases', struk(budi, [ani], [{ name: 'Gas', price: debt }])).expect(201);
    return { houseId, citra, ani, budi };
  };
  const propose = (houseId: string, from: Person, to: Person, amount: number, id = randomUUID()) =>
    http(app).post(`/api/v1/households/${houseId}/settlements`).set(bearer(from.token))
      .field('id', id).field('toUserId', to.id).field('amount', String(amount));
  const withProof = async (houseId: string, from: Person, to: Person, amount = 1000, file = PNG) =>
    (await propose(houseId, from, to, amount).attach('proof', file, 'bukti.png').expect(201)).body as { id: string; hasProof: boolean };

  it('L13: hanya pembayar dan penerima yang bisa membuka bukti; owner dan orang lain tidak', async () => {
    const { houseId, citra, ani, budi } = await house();
    const s = await withProof(houseId, ani, budi);
    expect(s.hasProof).toBe(true);
    expect(JSON.stringify(s)).not.toContain('proof_path');
    expect(storage.files.size).toBeGreaterThan(0);
    for (const who of [ani, budi]) {
      const res = await who.send('get', `/settlements/${s.id}/proof`).expect(200);
      expect(res.body.url).toMatch(/^https:\/\/storage\.test\/sign\//);
      expect(Object.keys(res.body)).toEqual(['url']);
    }
    // Citra adalah owner: jawabannya sama dengan untuk pelunasan yang tidak ada.
    const other = await citra.send('get', `/settlements/${s.id}/proof`).expect(404);
    const missing = await citra.send('get', `/settlements/${randomUUID()}/proof`).expect(404);
    expect(other.body).toEqual(missing.body);
    expect(other.body.code).toBe('SETTLEMENT_NOT_FOUND');
    // Penanda hasProof ada di saldo dan riwayat, tanpa nama file.
    const balances = await budi.send('get', '/balances').expect(200);
    expect(balances.body.pending[0].hasProof).toBe(true);
    const detail = await budi.send('get', `/balances/${ani.id}`).expect(200);
    expect(detail.body.history.find((h: { id: string }) => h.id === s.id).hasProof).toBe(true);
    expect(JSON.stringify([balances.body, detail.body])).not.toMatch(/proof_?[Pp]ath|\.png/);
  });

  it('tanpa bukti: hasProof false dan PROOF_NOT_FOUND', async () => {
    const { houseId, ani, budi } = await house();
    const s = (await propose(houseId, ani, budi, 1000).expect(201)).body;
    expect(s.hasProof).toBe(false);
    const res = await ani.send('get', `/settlements/${s.id}/proof`).expect(404);
    expect(res.body.code).toBe('PROOF_NOT_FOUND');
  });

  it('H9: PDF bernama .jpg, file terlalu besar, kosong, dan dua file ditolak INVALID_FILE', async () => {
    const { houseId, ani, budi } = await house();
    const before = storage.files.size;
    const bad = [
      propose(houseId, ani, budi, 1000).attach('proof', Buffer.from('%PDF-1.4 isi'), { filename: 'bukti.jpg', contentType: 'image/jpeg' }),
      propose(houseId, ani, budi, 1000).attach('proof', Buffer.concat([JPG, Buffer.alloc(6 * 1024 * 1024)]), 'besar.jpg'),
      propose(houseId, ani, budi, 1000).attach('proof', Buffer.alloc(0), 'kosong.jpg'),
      propose(houseId, ani, budi, 1000).attach('proof', PNG, 'a.png').attach('proof', PNG, 'b.png'),
      propose(houseId, ani, budi, 1000).attach('foto', PNG, 'a.png'),
      propose(houseId, ani, budi, 1000).attach('proof', Buffer.from('RIFF....WAVE'), 'a.webp'),
    ];
    for (const req of bad) {
      const res = await req;
      expect([res.status, res.body.code]).toEqual([400, 'INVALID_FILE']);
    }
    expect(storage.files.size).toBe(before);
    expect(await pendingCount(budi)).toBe(0);
  });

  const pendingCount = async (who: Person) =>
    ((await who.send('get', '/balances').expect(200)).body as { pending: unknown[] }).pending.length;

  it('jenis file dari isinya: JPG, PNG, dan WebP diterima walaupun Content-Type bohong', async () => {
    const { houseId, ani, budi } = await house(10_000);
    let n = 0;
    for (const [file, type] of [[JPG, 'image/jpeg'], [PNG, 'image/png'], [WEBP, 'image/webp']] as const) {
      const id = randomUUID();
      await propose(houseId, ani, budi, 1000, id).attach('proof', file, { filename: 'x.txt', contentType: 'text/plain' }).expect(201);
      const { proofPath } = await db.settlement.findUniqueOrThrow({ where: { id } });
      expect(storage.files.get(proofPath!)?.contentType).toBe(type);
      // Nama dibuat server: tidak memuat nama kiriman, ID pembelian, atau ID pengajuan.
      expect(proofPath).toMatch(new RegExp(`^${houseId}/[0-9a-f]{32}\\.(jpg|png|webp)$`));
      await ani.send('delete', `/settlements/${id}`).expect(204);
      n += 1;
    }
    expect(n).toBe(3);
  });

  it('unggah gagal: pengajuan tidak tersimpan dan bisa dicoba lagi dengan ID yang sama', async () => {
    const { houseId, ani, budi } = await house();
    const id = randomUUID();
    storage.failUpload = true;
    const res = await propose(houseId, ani, budi, 1000, id).attach('proof', PNG, 'a.png').expect(503);
    expect(res.body.code).toBe('STORAGE_UNAVAILABLE');
    expect(await pendingCount(budi)).toBe(0);
    storage.failUpload = false;
    await propose(houseId, ani, budi, 1000, id).attach('proof', PNG, 'a.png').expect(201);
  });

  it('pengajuan tanpa bukti tetap berhasil saat Storage gagal', async () => {
    const { houseId, ani, budi } = await house();
    storage.failUpload = storage.failSign = true;
    await propose(houseId, ani, budi, 1000).expect(201);
  });

  it('penolakan murah terjadi sebelum unggah, dan file yang kalah dihapus lagi', async () => {
    const { houseId, ani, budi } = await house(5_000);
    const uploads = storage.uploads;
    const over = await propose(houseId, ani, budi, 9_000).attach('proof', PNG, 'a.png').expect(409);
    expect(over.body.code).toBe('SETTLEMENT_EXCEEDS_DEBT');
    expect(storage.uploads).toBe(uploads);

    // Kiriman ulang dengan ID yang sama: bukti pertama utuh, tidak ada unggahan baru.
    const id = randomUUID();
    await propose(houseId, ani, budi, 1000, id).attach('proof', PNG, 'a.png').expect(201);
    const first = (await db.settlement.findUniqueOrThrow({ where: { id } })).proofPath!;
    const size = storage.files.size;
    const again = await propose(houseId, ani, budi, 1000, id).attach('proof', JPG, 'b.jpg').expect(201);
    expect(again.body.hasProof).toBe(true);
    expect(storage.files.size).toBe(size);
    expect((await db.settlement.findUniqueOrThrow({ where: { id } })).proofPath).toBe(first);
    expect(storage.files.has(first)).toBe(true);
  });

  it('dua kiriman bersamaan dengan ID yang sama menyisakan satu file', async () => {
    const { houseId, ani, budi } = await house();
    const id = randomUUID();
    const before = storage.files.size;
    const res = await Promise.all([
      propose(houseId, ani, budi, 1000, id).attach('proof', PNG, 'a.png'),
      propose(houseId, ani, budi, 1000, id).attach('proof', JPG, 'b.jpg'),
    ]);
    expect(res.map((r) => r.status)).toEqual([201, 201]);
    const { proofPath } = await db.settlement.findUniqueOrThrow({ where: { id } });
    expect(storage.files.size - before).toBe(1);
    expect(storage.files.has(proofPath!)).toBe(true);
  });

  it('batal menghapus file; gagal menghapus tidak menggagalkan pembatalan', async () => {
    const { houseId, ani, budi } = await house();
    const a = await withProof(houseId, ani, budi);
    const pathA = (await db.settlement.findUniqueOrThrow({ where: { id: a.id } })).proofPath!;
    await ani.send('delete', `/settlements/${a.id}`).expect(204);
    expect(storage.files.has(pathA)).toBe(false);

    const b = await withProof(houseId, ani, budi);
    const pathB = (await db.settlement.findUniqueOrThrow({ where: { id: b.id } })).proofPath!;
    storage.failRemove = true;
    await ani.send('delete', `/settlements/${b.id}`).expect(204);
    expect(storage.files.has(pathB)).toBe(true);
    await ani.send('get', `/settlements/${b.id}/proof`).expect(404);
  });

  it('ditolak: bukti tetap ada dan masih bisa dilihat berdua', async () => {
    const { houseId, ani, budi } = await house();
    const s = await withProof(houseId, ani, budi);
    await budi.send('post', `/settlements/${s.id}/reject`, { reason: 'Belum masuk' }).expect(200);
    await ani.send('get', `/settlements/${s.id}/proof`).expect(200);
  });

  it('mantan anggota dengan urusan belum selesai (B22) masih bisa melihat buktinya sendiri', async () => {
    const { houseId, ani, budi, citra } = await house();
    const s = await withProof(houseId, ani, budi);
    await db.householdMember.updateMany({ where: { userId: ani.id, householdId: houseId }, data: { leftAt: new Date() } });
    await ani.send('get', `/settlements/${s.id}/proof`).expect(200);
    await citra.send('get', `/settlements/${s.id}/proof`).expect(404);
  });

  /** Household yang utangnya lunas dan punya satu pengajuan ditolak beserta bukti. Mengembalikan path file. */
  const settledHouse = async () => {
    const { houseId, ani, budi, citra } = await house();
    const s = await withProof(houseId, ani, budi);
    await budi.send('post', `/settlements/${s.id}/reject`, { reason: 'Salah' }).expect(200);
    const path = (await db.settlement.findUniqueOrThrow({ where: { id: s.id } })).proofPath!;
    return { houseId, ani, budi, citra, path };
  };
  const pay = (houseId: string, from: Person, to: Person) =>
    db.settlement.create({
      data: { id: randomUUID(), householdId: houseId, fromUserId: from.id, toUserId: to.id, amount: 10_000, status: 'confirmed', createdBy: from.id, respondedAt: new Date() },
    });

  it('hapus household menghapus file bukti; Storage gagal tidak menggagalkannya', async () => {
    const a = await settledHouse();
    await a.citra.send('delete', '').expect(409); // utang belum lunas: tidak ada yang terhapus
    expect(storage.files.has(a.path)).toBe(true);
    await pay(a.houseId, a.ani, a.budi);
    await a.citra.send('delete', '').expect(204);
    expect(storage.files.has(a.path)).toBe(false);

    const b = await settledHouse();
    await pay(b.houseId, b.ani, b.budi);
    storage.failRemove = true;
    await b.citra.send('delete', '').expect(204);
    expect(storage.files.has(b.path)).toBe(true);
  });

  it('anggota terakhir yang keluar menghapus household beserta file buktinya', async () => {
    const a = await settledHouse();
    await pay(a.houseId, a.ani, a.budi);
    for (const who of [a.ani, a.budi]) await who.send('post', '/leave').expect(204);
    expect(storage.files.has(a.path)).toBe(true);
    await a.citra.send('post', '/leave').expect(204);
    expect(storage.files.has(a.path)).toBe(false);
  });
});

describe('StorageService (REST Supabase)', () => {
  const real = new StorageService();
  const calls: { url: string; init: RequestInit }[] = [];
  const KEY = 'sb_secret_contoh_rahasia';

  beforeEach(() => {
    calls.length = 0;
    process.env.SUPABASE_URL = 'https://abc.supabase.co/';
    process.env.SUPABASE_SECRET_KEY = KEY;
    vi.stubGlobal('fetch', async (url: string, init: RequestInit) => {
      calls.push({ url, init });
      return new Response(JSON.stringify({ signedURL: '/object/sign/proofs/h/x.png?token=t' }), { status: 200 });
    });
  });
  afterEach(() => {
    vi.unstubAllGlobals();
    delete process.env.SUPABASE_URL;
    delete process.env.SUPABASE_SECRET_KEY;
  });

  it('kunci hanya di header apikey; unggah tanpa menimpa; URL 5 menit', async () => {
    await real.upload('h/x.png', PNG, 'image/png');
    expect(calls[0].url).toBe('https://abc.supabase.co/storage/v1/object/proofs/h/x.png');
    const headers = calls[0].init.headers as Record<string, string>;
    expect(headers).toMatchObject({ apikey: KEY, 'x-upsert': 'false', 'Content-Type': 'image/png' });
    expect(headers).not.toHaveProperty('Authorization');

    expect(await real.signedUrl('h/x.png')).toBe('https://abc.supabase.co/storage/v1/object/sign/proofs/h/x.png?token=t');
    expect(JSON.parse(calls[1].init.body as string)).toEqual({ expiresIn: 300 });
    await real.remove(['h/x.png']);
    expect(calls[2].init.method).toBe('DELETE');
    expect(JSON.parse(calls[2].init.body as string)).toEqual({ prefixes: ['h/x.png'] });
  });

  it('kegagalan Storage tidak membocorkan kunci; hapus tidak pernah melempar', async () => {
    vi.stubGlobal('fetch', async () => new Response('x', { status: 500 }));
    const error = await real.upload('h/x.png', PNG, 'image/png').catch((e) => e);
    expect(error.code).toBe('STORAGE_UNAVAILABLE');
    expect(JSON.stringify(error.getResponse?.() ?? '') + error.message).not.toContain(KEY);
    await expect(real.remove(['h/x.png'])).resolves.toBeUndefined();
  });

  it('kunci salah tempel (memuat baris baru) tidak masuk log', async () => {
    const bad = 'sb_secret_RAHASIA\nSISA_KUNCI';
    process.env.SUPABASE_SECRET_KEY = bad;
    // Seperti fetch asli: header berisi baris baru dilempar dengan isi header di pesannya.
    vi.stubGlobal('fetch', async (_url: string, init: { headers: Record<string, string> }) => {
      throw new TypeError(`Headers.append: "${init.headers.apikey}" is an invalid header value.`);
    });
    const logged: string[] = [];
    const spy = (m: unknown) => void logged.push(String(m));
    const logger = vi.spyOn(Logger.prototype, 'error').mockImplementation(spy);
    const warn = vi.spyOn(Logger.prototype, 'warn').mockImplementation(spy);
    await real.upload('h/x.png', PNG, 'image/png').catch(() => {});
    await real.signedUrl('h/x.png').catch(() => {});
    await real.remove(['h/x.png']);
    logger.mockRestore();
    warn.mockRestore();
    expect(logged).toHaveLength(3);
    expect(logged.join('\n')).not.toMatch(/RAHASIA|SISA_KUNCI/);
  });

  it('env kosong: unggah gagal rapi, hapus diam', async () => {
    delete process.env.SUPABASE_SECRET_KEY;
    await expect(real.upload('h/x.png', PNG, 'image/png')).rejects.toMatchObject({ code: 'STORAGE_UNAVAILABLE' });
    await expect(real.remove(['h/x.png'])).resolves.toBeUndefined();
    expect(calls).toHaveLength(0);
  });
});
