import { existsSync } from 'node:fs';
import { defineConfig } from 'prisma/config';

if (existsSync('.env')) process.loadEnvFile();

export default defineConfig({
  schema: 'prisma/schema.prisma',
  migrations: { path: 'prisma/migrations' },
  // Boleh kosong: `prisma generate` saat build tidak butuh database.
  datasource: { url: process.env.DATABASE_URL ?? '' },
});
