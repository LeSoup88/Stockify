import type { PrismaService } from '../prisma/prisma.service.js';
import { AppError } from './app-error.js';

/**
 * Mencatat satu percobaan, lalu menolak jika sudah lebih dari `max` dalam jendela waktunya.
 * Satu pernyataan upsert, jadi request bersamaan tidak bisa lolos bersama-sama.
 */
export async function hitRateLimit(
  db: PrismaService,
  key: string,
  max: number,
  windowSeconds: number,
) {
  // Baris kedaluwarsa dibersihkan sambil jalan, supaya tabel tidak menumpuk.
  await db.$executeRaw`DELETE FROM rate_limits WHERE key IN
    (SELECT key FROM rate_limits WHERE reset_at <= now() FOR UPDATE SKIP LOCKED)`;
  const [row] = await db.$queryRaw<{ count: number; wait: number }[]>`
    INSERT INTO rate_limits AS r (key, count, reset_at)
    VALUES (${key}, 1, now() + make_interval(secs => ${windowSeconds}))
    ON CONFLICT (key) DO UPDATE SET
      count = CASE WHEN r.reset_at <= now() THEN 1 ELSE r.count + 1 END,
      reset_at = CASE WHEN r.reset_at <= now() THEN EXCLUDED.reset_at ELSE r.reset_at END
    RETURNING count, ceil(extract(epoch FROM reset_at - now()))::int AS wait`;
  if (row.count > max) {
    throw new AppError(
      429,
      'TOO_MANY_ATTEMPTS',
      `Terlalu banyak percobaan. Coba lagi ${Math.ceil(row.wait / 60)} menit lagi.`,
      { retryAfterSeconds: row.wait },
    );
  }
}
