import { randomUUID } from 'node:crypto';
import type { INestApplication } from '@nestjs/common';
import { Test } from '@nestjs/testing';
import request from 'supertest';
import { AppModule } from '../src/app.module.js';
import { setupApp } from '../src/app.setup.js';

export async function startApp() {
  const module = await Test.createTestingModule({ imports: [AppModule] }).compile();
  const app = setupApp(module.createNestApplication({ logger: false }));
  await app.init();
  return app;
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
