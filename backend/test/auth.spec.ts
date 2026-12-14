import type { INestApplication } from '@nestjs/common';
import { JwtService } from '@nestjs/jwt';
import { AVATARS } from '../src/catalog/catalog.js';
import { PrismaService } from '../src/prisma/prisma.service.js';
import { bearer, http, register, startApp, uniqueEmail } from './helpers.js';

describe('akun', () => {
  let app: INestApplication;
  let db: PrismaService;

  beforeAll(async () => {
    app = await startApp();
    db = app.get(PrismaService);
  });
  afterAll(() => app.close());

  const login = (email: string, password = 'rahasia123') =>
    http(app).post('/api/v1/auth/login').send({ email, password });
  const me = (token: string) => http(app).get('/api/v1/me').set(bearer(token));

  it('daftar: nama dipangkas, email jadi huruf kecil, password di-hash', async () => {
    const email = uniqueEmail();
    const res = await http(app)
      .post('/api/v1/auth/register')
      .send({ name: '  Andi  ', email: ` ${email.toUpperCase()} `, password: 'rahasia123' })
      .expect(201);
    expect(res.body.user).toEqual({
      id: expect.any(String),
      name: 'Andi',
      email,
      avatarKey: expect.any(String),
    });
    expect(AVATARS).toContain(res.body.user.avatarKey);
    const stored = await db.user.findUniqueOrThrow({ where: { email } });
    expect(stored.passwordHash).toMatch(/^\$2[aby]\$10\$/);

    await me(res.body.token).expect(200);
  });

  it('email yang sudah dipakai ditolak, juga dengan huruf besar', async () => {
    const { user } = await register(app);
    const res = await http(app)
      .post('/api/v1/auth/register')
      .send({ name: 'Budi', email: user.email.toUpperCase(), password: 'rahasia123' })
      .expect(409);
    expect(res.body.code).toBe('EMAIL_TAKEN');
  });

  it('isian daftar yang salah dijawab per field', async () => {
    const res = await http(app)
      .post('/api/v1/auth/register')
      // 37 huruf "é" = 74 byte, melewati batas bcrypt.
      .send({ name: '   ', email: 'bukan-email', password: 'é'.repeat(37) })
      .expect(400);
    expect(Object.keys(res.body.details).sort()).toEqual(['email', 'name', 'password']);
  });

  it('login: jawaban sama untuk email salah dan password salah', async () => {
    const { user } = await register(app);
    const ok = await login(user.email).expect(200);
    expect(ok.body.user).toEqual(user);
    const wrongPassword = await login(user.email, 'salah-sekali').expect(401);
    const unknownEmail = await login(uniqueEmail()).expect(401);
    expect(wrongPassword.body.code).toBe('INVALID_CREDENTIALS');
    expect(unknownEmail.body).toEqual(wrongPassword.body);
  });

  it('H8: setelah 5 kali salah, percobaan berikutnya ditolak walaupun benar', async () => {
    const { user } = await register(app);
    for (let i = 0; i < 5; i++) await login(user.email, 'salah-sekali').expect(401);
    const res = await login(user.email).expect(429);
    expect(res.body.code).toBe('TOO_MANY_ATTEMPTS');
    expect(res.body.details.retryAfterSeconds).toBeGreaterThan(800);
    expect(res.body.details.retryAfterSeconds).toBeLessThanOrEqual(900);

    // Setelah jendelanya lewat, bisa masuk lagi.
    await db.$executeRaw`UPDATE rate_limits SET reset_at = now() - interval '1 second'
      WHERE key LIKE ${`login:${user.email}|%`}`;
    await login(user.email).expect(200);
  });

  it('login berhasil mengulang hitungan', async () => {
    const { user } = await register(app);
    for (let round = 0; round < 2; round++) {
      for (let i = 0; i < 4; i++) await login(user.email, 'salah-sekali').expect(401);
      await login(user.email).expect(200);
    }
  });

  it('percobaan bersamaan tidak bisa melewati batas', async () => {
    const email = uniqueEmail();
    const results = await Promise.all(
      Array.from({ length: 12 }, () => login(email, 'salah-sekali')),
    );
    const statuses = results.map((r) => r.status);
    expect(statuses.filter((s) => s === 401)).toHaveLength(5);
    expect(statuses.filter((s) => s === 429)).toHaveLength(7);
  });

  it('baris kedaluwarsa dibersihkan', async () => {
    await db.rateLimit.create({
      data: { key: 'login:lama', count: 3, resetAt: new Date(Date.now() - 1000) },
    });
    await login(uniqueEmail());
    expect(await db.rateLimit.findUnique({ where: { key: 'login:lama' } })).toBeNull();
  });

  it('header kiriman klien tidak bisa mengganti IP', async () => {
    const email = uniqueEmail();
    const spoofed = (i: number) =>
      login(email, 'salah-sekali')
        .set('X-Forwarded-For', `10.0.0.${i}`)
        .set('X-Real-IP', `10.0.0.${i}`);
    for (let i = 0; i < 5; i++) await spoofed(i).expect(401);
    await spoofed(9).expect(429);
  });

  it('di Vercel, IP dari x-real-ip membedakan hitungan', async () => {
    vi.stubEnv('VERCEL', '1');
    const email = uniqueEmail();
    const from = (ip: string) => login(email, 'salah-sekali').set('X-Real-IP', ip);
    for (let i = 0; i < 5; i++) await from('1.1.1.1').expect(401);
    await from('1.1.1.1').expect(429);
    await from('2.2.2.2').expect(401);
    vi.unstubAllEnvs();
  });

  it('tanpa token, token palsu, atau token kedaluwarsa = UNAUTHORIZED', async () => {
    const { user } = await register(app);
    const expired = await new JwtService({ secret: process.env.JWT_SECRET }).signAsync({
      sub: user.id,
      v: 0,
      exp: Math.floor(Date.now() / 1000) - 10,
    });
    const forged = await new JwtService({ secret: 'kunci-lain' }).signAsync({ sub: user.id, v: 0 });
    for (const token of ['', 'ngawur', expired, forged]) {
      const res = await me(token).expect(401);
      expect(res.body.code).toBe('UNAUTHORIZED');
    }
  });

  it('GET /me tanpa household', async () => {
    const { token, user } = await register(app);
    const res = await me(token).expect(200);
    expect(res.body).toEqual({ user, activeHousehold: null, outstandingHouseholds: [] });
  });

  it('PATCH /me mengubah nama dan avatar, menolak yang tidak sah', async () => {
    const { token } = await register(app);
    const patch = (body: object) => http(app).patch('/api/v1/me').set(bearer(token)).send(body);
    const res = await patch({ name: ' Ani ', avatarKey: 'panda' }).expect(200);
    expect(res.body.user).toMatchObject({ name: 'Ani', avatarKey: 'panda' });
    await patch({ avatarKey: 'naga' }).expect(400);
    await patch({ name: null }).expect(400);
    await patch({ email: 'lain@example.com' }).expect(400);
  });

  it('H7: ganti password membatalkan sesi lain, perangkat ini tetap masuk', async () => {
    const { user } = await register(app);
    const hpA = (await login(user.email).expect(200)).body.token;
    const hpB = (await login(user.email).expect(200)).body.token;
    const change = (oldPassword: string) =>
      http(app)
        .post('/api/v1/me/password')
        .set(bearer(hpA))
        .send({ oldPassword, newPassword: 'password-baru' });

    const wrong = await change('salah-sekali').expect(401);
    expect(wrong.body.code).toBe('INVALID_CREDENTIALS');
    await me(hpA).expect(200);

    const { token } = (await change('rahasia123').expect(200)).body;
    await me(token).expect(200);
    await me(hpA).expect(401);
    await me(hpB).expect(401);
    await login(user.email).expect(401);
    await login(user.email, 'password-baru').expect(200);
  });
});
