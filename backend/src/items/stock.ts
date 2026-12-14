import type { Item, ItemStatus, Prisma } from '../generated/prisma/client.js';

export type Tracking = Pick<Item, 'quantity' | 'unit' | 'lowThreshold'>;

/** B13. Barang yang tidak dilacak memakai status manualnya. */
export function statusOf(
  { quantity, lowThreshold }: Pick<Item, 'quantity' | 'lowThreshold'>,
  manual: ItemStatus,
): ItemStatus {
  if (quantity === null) return manual;
  if (quantity === 0) return 'habis';
  return quantity <= (lowThreshold ?? 0) ? 'hampir_habis' : 'aman';
}

/** Log dan Shopping List mengikuti status (B15). Tidak melakukan apa-apa jika status tetap. */
async function followStatus(
  tx: Prisma.TransactionClient,
  userId: string,
  from: ItemStatus,
  { id: itemId, householdId, status: to }: Item,
) {
  if (from === to) return;
  await tx.itemStatusLog.create({
    data: { itemId, userId, fromStatus: from, toStatus: to },
  });
  if (to === 'aman') {
    await tx.shoppingListEntry.deleteMany({ where: { itemId } });
  } else {
    // B5: entri yang sudah ada dibiarkan, termasuk klaimnya.
    await tx.shoppingListEntry.createMany({
      data: [{ householdId, itemId, createdBy: userId }],
      skipDuplicates: true,
    });
  }
}

// Semua perubahan stok lewat dua fungsi ini, di dalam `inHousehold`.

/** Barang baru dianggap berawal dari Aman, jadi yang langsung Habis juga masuk daftar. */
export async function createItem(
  tx: Prisma.TransactionClient,
  userId: string,
  data: Omit<Prisma.ItemUncheckedCreateInput, 'createdBy' | keyof Tracking> & Tracking,
) {
  const item = await tx.item.create({
    data: { ...data, createdBy: userId, status: statusOf(data, data.status) },
  });
  await followStatus(tx, userId, 'aman', item);
  return item;
}

/** Field yang `undefined` tidak berubah. Status barang yang dilacak selalu dihitung ulang. */
export async function updateItem(
  tx: Prisma.TransactionClient,
  userId: string,
  item: Item,
  changes: Partial<Omit<Item, 'id' | 'householdId' | 'createdBy' | 'createdAt'>>,
) {
  const { quantity = item.quantity, lowThreshold = item.lowThreshold } = changes;
  const status = statusOf({ quantity, lowThreshold }, changes.status ?? item.status);
  const updated = await tx.item.update({
    where: { id: item.id },
    data: { ...changes, status },
  });
  await followStatus(tx, userId, item.status, updated);
  return updated;
}

/**
 * Setelah barang dibeli (B16). `bought` hanya dipakai untuk barang yang dilacak.
 * Entri diurus di sini juga, karena status yang tetap tidak memicu `followStatus`.
 */
export async function restock(
  tx: Prisma.TransactionClient,
  userId: string,
  item: Item,
  bought: number,
) {
  const { status } = await updateItem(
    tx,
    userId,
    item,
    item.quantity === null ? { status: 'aman' } : { quantity: item.quantity + bought },
  );
  const where = { itemId: item.id };
  if (status === 'aman') await tx.shoppingListEntry.deleteMany({ where });
  else await tx.shoppingListEntry.updateMany({ where, data: { claimedBy: null } });
}

/** Saat pembelian dihapus (B20). Barang yang kini tidak dilacak tidak berubah. */
export async function unstock(
  tx: Prisma.TransactionClient,
  userId: string,
  item: Item,
  bought: number,
) {
  if (item.quantity === null) return;
  await updateItem(tx, userId, item, { quantity: Math.max(0, item.quantity - bought) });
}
