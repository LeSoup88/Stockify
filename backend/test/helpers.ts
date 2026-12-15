import { randomUUID } from 'node:crypto';
import type { INestApplication } from '@nestjs/common';
import { Test } from '@nestjs/testing';
import request from 'supertest';
import { AppModule } from '../src/app.module.js';
import { AppError } from '../src/common/app-error.js';
import { StorageService } from '../src/storage/storage.service.js';
import { setupApp } from '../src/app.setup.js';
import type { Prisma } from '../src/generated/prisma/client.js';
import type { PrismaService } from '../src/prisma/prisma.service.js';

/** Pengganti Storage di tes: tidak menyentuh Supabase dan tidak butuh internet. */
export class FakeStorage {
  files = new Map<string, { bytes: Buffer; contentType: string }>();
  failUpload = false;
  failRemove = false;
  failSign = false;
  uploads = 0;
  upload = async (path: string, bytes: Buffer, contentType: string) => {
    if (this.failUpload) throw new AppError(503, 'STORAGE_UNAVAILABLE', 'Penyimpanan bermasalah.');
    this.uploads += 1;
    if (this.files.has(path)) throw new Error('menimpa file lain');
    this.files.set(path, { bytes, contentType });
  };
  remove = async (paths: string[]) => {
    if (this.failRemove) return;
    for (const path of paths) this.files.delete(path);
  };
  signedUrl = async (path: string) => {
    if (this.failSign) throw new AppError(503, 'STORAGE_UNAVAILABLE', 'Penyimpanan bermasalah.');
    if (!this.files.has(path)) throw new Error('file tidak ada');
    return `https://storage.test/sign/${path}?token=abc`;
  };
}

export async function startApp(storage = new FakeStorage()) {
  const module = await Test.createTestingModule({ imports: [AppModule] })
    .overrideProvider(StorageService)
    .useValue(storage)
    .compile();
  const app = setupApp(module.createNestApplication({ logger: false }));
  await app.init();
  return Object.assign(app, { storage });
}

export const http = (app: INestApplication) => request(app.getHttpServer());

export const bearer = (token: string) => ({ Authorization: `Bearer ${token}` });

export const uniqueEmail = () => `uji-${randomUUID()}@example.com`;

export async function register(app: INestApplication, name = 'Andi') {
  const res = await http(app)
    .post('/api/v1/auth/register')
    .send({ name, email: uniqueEmail(), password: 'rahasia123' })
    .expect(201);
  return res.body as {
    token: string;
    user: { id: string; name: string; email: string; avatarKey: string };
  };
}

/** Orang pertama menjadi owner "Kos Melati". `send` sudah memakai token dan alamat household-nya. */
export async function kosMelati(app: INestApplication, ...names: string[]) {
  const sessions = [];
  for (const name of names) sessions.push(await register(app, name));
  const { body: house } = await http(app)
    .post('/api/v1/households')
    .set(bearer(sessions[0].token))
    .send({ name: 'Kos Melati' })
    .expect(201);
  for (const { token } of sessions.slice(1)) {
    await http(app)
      .post('/api/v1/households/join')
      .set(bearer(token))
      .send({ inviteCode: house.inviteCode })
      .expect(200);
  }
  const people = sessions.map(({ token, user }) => ({
    id: user.id,
    token,
    send: (method: 'get' | 'post' | 'put' | 'patch' | 'delete', path: string, body?: object) =>
      http(app)[method](`/api/v1/households/${house.id}${path}`).set(bearer(token)).send(body),
  }));
  return { houseId: house.id as string, people };
}

/**
 * Menahan antrean household sampai semua request lewat guard dan ikut antre, menjalankan
 * `meanwhile`, lalu melepasnya. Request diproses menurut urutan `requests`.
 */
export async function queued(
  db: PrismaService,
  houseId: string,
  requests: (() => request.Test)[],
  meanwhile: (tx: Prisma.TransactionClient) => Promise<unknown> = async () => {},
) {
  const { sent } = await db.$transaction(async (tx) => {
    const [{ holder }] = await tx.$queryRaw<{ holder: number }[]>`
      SELECT pg_backend_pid() AS holder FROM households WHERE id = ${houseId}::uuid FOR UPDATE`;
    const sent: Promise<request.Response>[] = [];
    for (const send of requests) {
      sent.push(send().then((res) => res));
      // Dihitung dari penahannya, jadi antrean milik tes lain tidak ikut.
      for (let waiting = 0; waiting < sent.length; ) {
        const [{ n }] = await db.$queryRaw<{ n: bigint }[]>`
          WITH RECURSIVE waiting AS (
              SELECT pid FROM pg_stat_activity WHERE ${holder}::int = ANY(pg_blocking_pids(pid))
            UNION
              SELECT a.pid FROM pg_stat_activity a JOIN waiting w ON w.pid = ANY(pg_blocking_pids(a.pid))
          ) SELECT count(*) AS n FROM waiting`;
        waiting = Number(n);
      }
    }
    await meanwhile(tx);
    return { sent }; // Dibungkus, supaya transaksi tidak ikut menunggu request-nya.
  }, { timeout: 10_000 });
  return Promise.all(sent);
}

export type Person = Awaited<ReturnType<typeof kosMelati>>['people'][number];

export const TELUR = { name: 'Telur', categoryId: 4, iconKey: 'egg', isPersonal: false };

/** Isi `POST /purchases`: dibayar `payer`, dibagi ke `participants`. */
export const struk = (payer: Person, participants: Person[], lines: object[], purchasedAt = new Date()) => ({
  id: randomUUID(),
  purchasedAt: purchasedAt.toISOString(),
  payerId: payer.id,
  participantIds: participants.map(({ id }) => id),
  lines,
});
