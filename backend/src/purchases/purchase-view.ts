import type { HouseholdMember, Prisma, User } from '../generated/prisma/client.js';

export const purchaseDetails = {
  payer: true,
  creator: true,
  items: { include: { item: true, owner: true } },
  shares: { include: { user: true } },
} satisfies Prisma.PurchaseInclude;

export type PurchaseRow = Prisma.PurchaseGetPayload<{ include: typeof purchaseDetails }>;
type LineRow = PurchaseRow['items'][number];

export const personOf = ({ id, name, avatarKey }: User) => ({ userId: id, name, avatarKey });

/**
 * Struk yang isinya hanya barang pribadi orang lain dianggap tidak ada (PRD bagian 7). Mantan
 * anggota hanya melihat struk yang ia bayar atau tanggung (B22).
 */
export const visiblePurchases = ({ householdId, userId, leftAt }: HouseholdMember) =>
  ({
    householdId,
    OR: leftAt
      ? [{ payerId: userId }, { shares: { some: { userId } } }]
      : [
          { payerId: userId },
          { items: { some: { ownerUserId: null } } },
          { items: { some: { ownerUserId: userId } } },
        ],
  }) satisfies Prisma.PurchaseWhereInput;

/**
 * Satu-satunya tempat baris struk diubah menjadi jawaban API, supaya nama barang pribadi selalu
 * disamarkan. Yang boleh melihatnya hanya pemilik dan pembayar.
 */
function lineView(line: LineRow, payerId: string, viewerId: string) {
  const { id, price, owner, ownerUserId, item } = line;
  const isMasked = ownerUserId !== null && ownerUserId !== viewerId && payerId !== viewerId;
  const base = { id, price, owner: owner && personOf(owner), isMasked };
  if (isMasked) return { ...base, name: null, itemId: null, iconKey: null, quantity: null, unit: null };
  // Barang yang sejak itu menjadi milik pribadi orang lain tidak ikut terungkap.
  const itemOwner = item?.ownerUserId ?? null;
  const current = itemOwner === null || itemOwner === viewerId || itemOwner === ownerUserId ? item : null;
  return {
    ...base,
    name: line.name,
    itemId: current?.id ?? null,
    iconKey: current?.iconKey ?? null,
    quantity: line.quantity,
    unit: line.unit,
  };
}

/** Termahal dulu. Tidak memakai nama, karena urutannya bisa membocorkan nama yang disamarkan. */
const byPrice = (a: LineRow, b: LineRow) => b.price - a.price || a.id.localeCompare(b.id);

export function purchaseView(purchase: PurchaseRow, viewerId: string) {
  const { id, purchasedAt, payer, payerId, creator, items, shares } = purchase;
  return {
    id,
    purchasedAt,
    total: items.reduce((sum, { price }) => sum + price, 0),
    payer: personOf(payer),
    createdBy: personOf(creator),
    lines: items.toSorted(byPrice).map((line) => lineView(line, payerId, viewerId)),
    shares: shares
      .map(({ user, amount }) => ({ ...personOf(user), amount }))
      .sort((a, b) => a.name.localeCompare(b.name, 'id') || a.userId.localeCompare(b.userId)),
  };
}
