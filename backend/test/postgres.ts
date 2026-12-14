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
  try {
    // Server dan tes masuk sebagai pemilik tabel yang BUKAN superuser, seperti di Supabase,
    // supaya RLS benar-benar teruji. `tamu` mewakili peran lain (mis. anon).
    const admin = postgres.getPgClient();
    await admin.connect();
    await admin.query(`CREATE ROLE stockify LOGIN PASSWORD 'stockify'`);
    await admin.query('CREATE ROLE tamu NOLOGIN');
    await admin.query('GRANT tamu TO stockify');
    await admin.query('CREATE DATABASE stockify OWNER stockify');
    await admin.end();
    process.env.DATABASE_URL = `postgresql://stockify:stockify@127.0.0.1:${port}/stockify`;
    process.env.JWT_SECRET = 'kunci-khusus-tes-yang-panjangnya-cukup';
    // Dua kali: migrasi dan seed harus aman diulang.
    execSync('npm run db:setup', { stdio: 'pipe' });
    execSync('npm run db:setup', { stdio: 'pipe' });
  } catch (error) {
    await postgres.stop();
    throw error;
  }
  return () => postgres.stop();
}
