import { Injectable } from '@nestjs/common';
import { isUUID } from 'class-validator';
import { AppError } from '../common/app-error.js';
import { householdNotFound } from '../common/household.guard.js';
import { inHousehold } from '../common/household-lock.js';
import { isUniqueViolation } from '../common/prisma-errors.js';
import { validationError } from '../common/validation.js';
import type { HouseholdMember, Item, Prisma } from '../generated/prisma/client.js';
import { MAX_QUANTITY } from '../items/dto.js';
import { itemNotFound, visibleItems } from '../items/items.service.js';
import { restock, unstock } from '../items/stock.js';
import { PrismaService } from '../prisma/prisma.service.js';
import type { CreatePurchaseDto, PurchaseLineDto } from './dto.js';
import {
  purchaseDetails,
  type PurchaseRow,
  purchaseView,
  visiblePurchases,
} from './purchase-view.js';
import { splitBill } from './split-bill.js';

const PAGE_SIZE = 20;
const MAX_TOTAL = 1_000_000_000;
const MINUTE = 60_000;
const DAY = 24 * 60 * MINUTE;
const WIB = 7 * 60 * MINUTE;

const purchaseNotFound = () =>
  new AppError(404, 'PURCHASE_NOT_FOUND', 'Pembelian tidak ditemukan.');

const duplicateId = () =>
  new AppError(409, 'DUPLICATE_ID', 'Pembelian ini tidak bisa disimpan. Catat ulang dari awal.');

/** Awal bulan berjalan dan bulan berikutnya menurut WIB. */
function monthRange(now = Date.now()) {
  const local = new Date(now + WIB);
  const start = (offset: number) =>
    new Date(Date.UTC(local.getUTCFullYear(), local.getUTCMonth() + offset, 1) - WIB);
  return { gte: start(0), lt: start(1) };
}

function assertDate(purchasedAt: Date) {
  const age = Date.now() - purchasedAt.getTime();
  if (age < -5 * MINUTE) throw validationError({ purchasedAt: 'Tanggal tidak boleh di masa depan.' });
  // 366 hari, supaya "tepat setahun lalu" tetap diterima di tahun kabisat.
  if (!(age <= 366 * DAY)) throw validationError({ purchasedAt: 'Tanggal maksimal 1 tahun ke belakang.' });
}

/** Aturan yang tidak bergantung pada isi database. */
function assertLines(lines: PurchaseLineDto[]) {
  const errors: Record<string, string> = {};
  const seen = new Set<string>();
  for (const [i, { itemId, name, entryId }] of lines.entries()) {
    if ((itemId === undefined) === (name === undefined)) {
      errors[`lines.${i}.name`] = 'Pilih barang atau ketik nama, salah satu saja.';
    } else if (itemId && entryId) {
      errors[`lines.${i}.entryId`] = 'Hanya untuk entri bebas.';
    } else if (itemId && seen.has(itemId)) {
      errors[`lines.${i}.itemId`] = 'Barang ini sudah ada di baris lain.';
    }
    if (itemId) seen.add(itemId);
  }
  if (lines.reduce((sum, { price }) => sum + price, 0) > MAX_TOTAL) {
    errors.lines = 'Total belanja maksimal Rp1.000.000.000.';
  }
  if (Object.keys(errors).length > 0) throw validationError(errors);
}

function quantityError(item: Item | null, quantity: number | undefined) {
  if (!item || item.quantity === null) {
    return quantity === undefined ? undefined : 'Jumlah barang ini tidak dilacak.';
  }
  if (quantity === undefined) return 'Isi jumlah yang dibeli.';
  if (item.quantity + quantity > MAX_QUANTITY) return `Stok maksimal ${MAX_QUANTITY}.`;
}

/** B18 dan B19. null = boleh dihapus. */
function deleteError(purchase: PurchaseRow, userId: string, members: HouseholdMember[]) {
  const { payerId, createdBy, shares } = purchase;
  const isOwner = members.some((m) => m.userId === userId && m.role === 'owner');
  if (!isOwner && userId !== payerId && userId !== createdBy) {
    return new AppError(403, 'FORBIDDEN', 'Hanya pencatat, pembayar, atau owner yang bisa menghapus pembelian ini.');
  }
  const active = new Set(members.map((m) => m.userId));
  if (![payerId, ...shares.map((share) => share.userId)].every((id) => active.has(id))) {
    return new AppError(409, 'PURCHASE_HAS_FORMER_MEMBER', 'Pembelian ini tidak bisa dihapus karena melibatkan mantan anggota.');
  }
  return null;
}

@Injectable()
export class PurchasesService {
  constructor(private readonly prisma: PrismaService) {}

  /**
   * Anggota aktif menurut transaksi ini. Guard memeriksa sebelum antrean, jadi pengguna bisa saja
   * sudah keluar atau berganti peran selama menunggu.
   */
  private async activeMembers(tx: Prisma.TransactionClient, { householdId, userId }: HouseholdMember) {
    const members = await tx.householdMember.findMany({ where: { householdId, leftAt: null } });
    if (!members.some((m) => m.userId === userId)) throw householdNotFound();
    return members;
  }

  async list(member: HouseholdMember, page = 1) {
    const where = visiblePurchases(member);
    const thisMonth = { ...where, purchasedAt: monthRange() };
    const [rows, count, sum] = await Promise.all([
      this.prisma.purchase.findMany({
        where,
        include: purchaseDetails,
        orderBy: [{ purchasedAt: 'desc' }, { id: 'desc' }],
        skip: (page - 1) * PAGE_SIZE,
        take: PAGE_SIZE + 1, // Satu lebih, untuk mengetahui ada halaman berikutnya.
      }),
      this.prisma.purchase.count({ where: thisMonth }),
      this.prisma.purchaseItem.aggregate({ where: { purchase: thisMonth }, _sum: { price: true } }),
    ]);
    return {
      purchases: rows.slice(0, PAGE_SIZE).map((row) => purchaseView(row, member.userId)),
      hasMore: rows.length > PAGE_SIZE,
      monthSummary: { total: sum._sum.price ?? 0, count },
    };
  }

  private async find(db: Prisma.TransactionClient, member: HouseholdMember, id: string) {
    const purchase = isUUID(id)
      ? await db.purchase.findFirst({
          where: { id, ...visiblePurchases(member) },
          include: purchaseDetails,
        })
      : null;
    if (!purchase) throw purchaseNotFound();
    return purchase;
  }

  async get(member: HouseholdMember, id: string) {
    const purchase = await this.find(this.prisma, member, id);
    const members = await this.activeMembers(this.prisma, member);
    const error = deleteError(purchase, member.userId, members);
    return {
      ...purchaseView(purchase, member.userId),
      canDelete: error === null,
      // Yang memang tidak berhak menghapus tidak perlu alasan.
      deleteBlockedReason: error && error.code !== 'FORBIDDEN' ? error.message : null,
    };
  }

  remove(member: HouseholdMember, id: string) {
    return inHousehold(this.prisma, member.householdId, async (tx) => {
      const members = await this.activeMembers(tx, member);
      const purchase = await this.find(tx, member, id);
      const error = deleteError(purchase, member.userId, members);
      if (error) throw error;
      for (const { item, quantity } of purchase.items) {
        if (item && quantity !== null) await unstock(tx, member.userId, item, quantity);
      }
      await tx.purchase.delete({ where: { id } });
    });
  }

  async create(member: HouseholdMember, dto: CreatePurchaseDto) {
    try {
      const purchase = await inHousehold(this.prisma, member.householdId, (tx) =>
        this.save(tx, member, dto),
      );
      return purchaseView(purchase, member.userId);
    } catch (error) {
      // ID yang sama dikirim bersamaan ke dua household berbeda.
      if (isUniqueViolation(error)) throw duplicateId();
      throw error;
    }
  }

  private async save(
    tx: Prisma.TransactionClient,
    member: HouseholdMember,
    { id, purchasedAt, payerId, participantIds, lines }: CreatePurchaseDto,
  ): Promise<PurchaseRow> {
    const { householdId, userId } = member;
    const active = new Set((await this.activeMembers(tx, member)).map((m) => m.userId));

    // Diperiksa paling awal: kiriman ulang tetap berhasil walaupun barangnya sudah berubah.
    const existing = await tx.purchase.findUnique({ where: { id }, include: purchaseDetails });
    if (existing) {
      if (existing.householdId !== householdId || existing.createdBy !== userId) throw duplicateId();
      return existing;
    }

    const date = new Date(purchasedAt);
    assertDate(date);
    assertLines(lines);
    if (![payerId, ...participantIds].every((person) => active.has(person))) {
      throw new AppError(404, 'MEMBER_NOT_FOUND', 'Pembayar atau peserta sudah bukan anggota household ini.');
    }

    const items = await tx.item.findMany({
      where: { id: { in: lines.flatMap(({ itemId }) => itemId ?? []) }, ...visibleItems(member) },
    });
    const bought = lines.map(({ itemId, name, price, quantity }) => {
      const item = itemId ? items.find(({ id }) => id === itemId) : null;
      if (item === undefined) throw itemNotFound();
      return { item, name, price, quantity, ownerUserId: item?.ownerUserId ?? null };
    });
    const errors = bought.flatMap(({ item, quantity }, i) => {
      const message = quantityError(item, quantity);
      return message ? [[`lines.${i}.quantity`, message]] : [];
    });
    if (errors.length > 0) throw validationError(Object.fromEntries(errors));

    const hasShared = bought.some(({ ownerUserId }) => ownerUserId === null);
    if (hasShared !== participantIds.length > 0) {
      throw validationError({
        participantIds: hasShared
          ? 'Pilih minimal satu peserta patungan.'
          : 'Semua barangnya pribadi, jadi tidak ada peserta patungan.',
      });
    }

    const shares = splitBill(bought, payerId, participantIds);
    await tx.purchase.create({
      data: {
        id,
        householdId,
        payerId,
        createdBy: userId,
        purchasedAt: date,
        items: {
          createMany: {
            data: bought.map(({ item, name, price, quantity, ownerUserId }) => ({
              itemId: item?.id,
              name: item?.name ?? name!,
              price,
              quantity,
              unit: item?.unit,
              ownerUserId,
            })),
          },
        },
        shares: {
          createMany: { data: Array.from(shares, ([userId, amount]) => ({ userId, amount })) },
        },
      },
    });

    for (const { item, quantity = 0 } of bought) {
      if (item) await restock(tx, userId, item, quantity);
    }
    // Entri bebas yang sudah tidak ada diabaikan: mungkin orang lain juga membelinya.
    await tx.shoppingListEntry.deleteMany({
      where: { id: { in: lines.flatMap(({ entryId }) => entryId ?? []) }, householdId, itemId: null },
    });
    return tx.purchase.findUniqueOrThrow({ where: { id }, include: purchaseDetails });
  }
}
