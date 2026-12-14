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
