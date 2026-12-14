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

/** Masih ada saldo yang belum nol atau pengajuan menunggu. */
export async function hasOpenBalance(
  db: Prisma.TransactionClient,
  householdId: string,
  userId: string,
) {
  const balances = await balancesOf(db, householdId, userId);
  if ([...balances.values()].some((balance) => balance !== 0)) return true;
  return (await db.settlement.count({ where: pendingOf(householdId, userId) })) > 0;
}
