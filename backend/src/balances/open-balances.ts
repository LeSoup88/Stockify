import type { Prisma } from '../generated/prisma/client.js';

/**
 * Saldo `userId` terhadap tiap orang yang pernah bertransaksi dengannya (B4, ERD "Query Saldo").
 * Positif = orang itu berutang ke `userId`.
 */
export async function balancesOf(
  db: Prisma.TransactionClient,
  householdId: string,
  userId: string,
): Promise<Map<string, number>> {
  const rows = await db.$queryRaw<{ other: string; balance: bigint }[]>`
    SELECT other, SUM(amount) AS balance FROM (
        SELECT s.user_id AS other, s.amount
        FROM purchases p JOIN purchase_shares s ON s.purchase_id = p.id
        WHERE p.household_id = ${householdId}::uuid AND p.payer_id = ${userId}::uuid
      UNION ALL
        SELECT p.payer_id, -s.amount
        FROM purchase_shares s JOIN purchases p ON p.id = s.purchase_id
        WHERE p.household_id = ${householdId}::uuid AND s.user_id = ${userId}::uuid
      UNION ALL
        SELECT from_user_id, -amount FROM settlements
        WHERE household_id = ${householdId}::uuid AND to_user_id = ${userId}::uuid AND status = 'confirmed'
      UNION ALL
        SELECT to_user_id, amount FROM settlements
        WHERE household_id = ${householdId}::uuid AND from_user_id = ${userId}::uuid AND status = 'confirmed'
    ) debts
    WHERE other <> ${userId}::uuid
    GROUP BY other`;
  return new Map(rows.map(({ other, balance }) => [other, Number(balance)]));
}

/** Pengajuan pelunasan yang belum ditanggapi, dari atau kepada `userId`. */
export const pendingOf = (householdId: string, userId: string) =>
  ({
    householdId,
    status: 'pending',
    OR: [{ fromUserId: userId }, { toUserId: userId }],
  }) satisfies Prisma.SettlementWhereInput;

/** Urusan uang yang belum selesai. null = semuanya sudah selesai. */
export type OpenMatter = 'balance' | 'pending' | null;

export async function openMatter(
  db: Prisma.TransactionClient,
  householdId: string,
  userId: string,
): Promise<OpenMatter> {
  const balances = await balancesOf(db, householdId, userId);
  if ([...balances.values()].some((balance) => balance !== 0)) return 'balance';
  return (await db.settlement.count({ where: pendingOf(householdId, userId) })) > 0 ? 'pending' : null;
}

/** Sama, untuk seluruh household termasuk antar mantan anggota (B21, query dari ERD). */
export async function openHouseholdMatter(
  db: Prisma.TransactionClient,
  householdId: string,
): Promise<OpenMatter> {
  const open = await db.$queryRaw<unknown[]>`
    SELECT 1 FROM (
        SELECT s.user_id AS d, p.payer_id AS c, s.amount
        FROM purchase_shares s JOIN purchases p ON p.id = s.purchase_id
        WHERE p.household_id = ${householdId}::uuid AND s.user_id <> p.payer_id
      UNION ALL
        SELECT from_user_id, to_user_id, -amount
        FROM settlements WHERE household_id = ${householdId}::uuid AND status = 'confirmed'
    ) debts
    GROUP BY LEAST(d, c), GREATEST(d, c)
    HAVING SUM(CASE WHEN d < c THEN amount ELSE -amount END) <> 0
    LIMIT 1`;
  if (open.length > 0) return 'balance';
  return (await db.settlement.count({ where: { householdId, status: 'pending' } })) > 0 ? 'pending' : null;
}
