import type { HouseholdMember, Prisma } from '../generated/prisma/client.js';
import type { PrismaService } from '../prisma/prisma.service.js';
import { findMember, householdNotFound } from './household.guard.js';

/**
 * Transaksi yang antre per household (ERD, "Transaksi & Konkurensi"). Kunci ini selalu diambil
 * paling awal, jadi dua perubahan bersamaan tidak saling menimpa dan tidak saling mengunci.
 *
 * Guard memeriksa sebelum antrean, jadi keanggotaan dibaca ulang di sini: `work` menerima
 * keanggotaan dan peran yang terbaru, dan orang yang sudah keluar selama antre ditolak
 * (kecuali `allowFormer`, pasangan dari `AllowFormer` di guard).
 */
export const inHousehold = <T>(
  db: PrismaService,
  { householdId, userId }: HouseholdMember,
  work: (tx: Prisma.TransactionClient, member: HouseholdMember) => Promise<T>,
  allowFormer = false,
) =>
  db.$transaction(async (tx) => {
    const locked = await tx.$queryRaw<unknown[]>`
      SELECT 1 FROM households WHERE id = ${householdId}::uuid FOR UPDATE`;
    if (locked.length === 0) throw householdNotFound();
    return work(tx, await findMember(tx, householdId, userId, allowFormer));
  });
