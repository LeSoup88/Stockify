import type { Prisma } from '../generated/prisma/client.js';
import type { PrismaService } from '../prisma/prisma.service.js';
import { householdNotFound } from './household.guard.js';

/**
 * Transaksi yang antre per household (ERD, "Transaksi & Konkurensi"). Kunci ini selalu diambil
 * paling awal, jadi dua perubahan bersamaan tidak saling menimpa dan tidak saling mengunci.
 */
export const inHousehold = <T>(
  db: PrismaService,
  householdId: string,
  work: (tx: Prisma.TransactionClient) => Promise<T>,
) =>
  db.$transaction(async (tx) => {
    const locked = await tx.$queryRaw<unknown[]>`
      SELECT 1 FROM households WHERE id = ${householdId}::uuid FOR UPDATE`;
    if (locked.length === 0) throw householdNotFound();
    return work(tx);
  });
