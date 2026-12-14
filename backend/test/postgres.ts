import { execSync } from 'node:child_process';
import { mkdtempSync } from 'node:fs';
import { createServer } from 'node:net';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import EmbeddedPostgres from 'embedded-postgres';

function freePort(): Promise<number> {
  return new Promise((resolve, reject) => {
    const server = createServer().once('error', reject);
    server.listen(0, '127.0.0.1', () => {
      const { port } = server.address() as { port: number };
      server.close(() => resolve(port));
    });
  });
}

/** Menyalakan Postgres sementara. DATABASE_URL selalu ditimpa agar tes tidak pernah menyentuh Supabase. */
export default async function setup() {
  const port = await freePort();
  const postgres = new EmbeddedPostgres({
    databaseDir: mkdtempSync(join(tmpdir(), 'stockify-test-')),
    port,
    user: 'postgres',
    password: 'postgres',
    persistent: false,
    initdbFlags: ['--encoding=UTF8', '--locale=C'],
    onLog: () => {},
  });
  await postgres.initialise();
  await postgres.start();
  process.env.DATABASE_URL = `postgresql://postgres:postgres@127.0.0.1:${port}/postgres`;
  try {
    // Dua kali: migrasi dan seed harus aman diulang.
    execSync('npm run db:setup', { stdio: 'pipe' });
    execSync('npm run db:setup', { stdio: 'pipe' });
  } catch (error) {
    await postgres.stop();
    throw error;
  }
  return () => postgres.stop();
}
