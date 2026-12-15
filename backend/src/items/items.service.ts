import { Injectable } from '@nestjs/common';
import { isUUID } from 'class-validator';
import { AppError } from '../common/app-error.js';
import { inHousehold } from '../common/household-lock.js';
import { isUniqueViolation } from '../common/prisma-errors.js';
import { validationError } from '../common/validation.js';
import type { HouseholdMember, Item, ItemStatus, Prisma } from '../generated/prisma/client.js';
import { PrismaService } from '../prisma/prisma.service.js';
import type { CreateItemDto, UpdateItemDto } from './dto.js';
import { createItem, type Tracking, updateItem } from './stock.js';

/** Barang bersama + barang pribadi sendiri. Barang lain dianggap tidak ada. */
export const visibleItems = ({ householdId, userId }: HouseholdMember) =>
  ({
    householdId,
    OR: [{ ownerUserId: null }, { ownerUserId: userId }],
  }) satisfies Prisma.ItemWhereInput;

export const itemNotFound = () =>
  new AppError(404, 'ITEM_NOT_FOUND', 'Barang tidak ditemukan.');

const itemIsTracked = () =>
  new AppError(409, 'ITEM_IS_TRACKED', 'Barang ini dilacak jumlahnya. Ubah jumlahnya, bukan statusnya.');

const itemNotTracked = () =>
  new AppError(409, 'ITEM_NOT_TRACKED', 'Jumlah barang ini tidak dilacak.');

const canEdit = (item: Item, member: HouseholdMember) =>
  item.ownerUserId === null
    ? item.createdBy === member.userId || member.role === 'owner'
    : item.ownerUserId === member.userId;

const details = {
  category: true,
  shoppingListEntries: { select: { id: true } },
} satisfies Prisma.ItemInclude;

const toView = (
  item: Prisma.ItemGetPayload<{ include: typeof details }>,
  member: HouseholdMember,
) => ({
  id: item.id,
  name: item.name,
  categoryId: item.categoryId,
  categoryName: item.category.name,
  iconKey: item.iconKey,
  isPersonal: item.ownerUserId !== null,
  status: item.status,
  quantity: item.quantity,
  unit: item.unit,
  lowThreshold: item.lowThreshold,
  createdBy: item.createdBy,
  inShoppingList: item.shoppingListEntries.length > 0,
  canEdit: canEdit(item, member),
});

const STATUS_ORDER = ['habis', 'hampir_habis', 'aman'];

/** Field yang tidak dikirim memakai nilai lama, lalu ketiganya harus terisi atau kosong semua. */
function mergeTracking(old: Tracking, dto: Partial<Tracking>): Tracking {
  const next = {
    quantity: dto.quantity === undefined ? old.quantity : dto.quantity,
    unit: dto.unit === undefined ? old.unit : dto.unit,
    lowThreshold: dto.lowThreshold === undefined ? old.lowThreshold : dto.lowThreshold,
  };
  const empty = Object.entries(next).filter(([, value]) => value === null);
  if (empty.length === 1 || empty.length === 2) {
    throw validationError(
      Object.fromEntries(empty.map(([field]) => [field, 'Wajib diisi jika jumlah dilacak.'])),
    );
  }
  return next;
}

@Injectable()
export class ItemsService {
  constructor(private readonly prisma: PrismaService) {}

  async list(member: HouseholdMember) {
    const items = await this.prisma.item.findMany({
      where: visibleItems(member),
      include: details,
    });
    return items
      .map((item) => toView(item, member))
      .sort(
        (a, b) =>
          STATUS_ORDER.indexOf(a.status) - STATUS_ORDER.indexOf(b.status) ||
          a.name.localeCompare(b.name, 'id'),
      );
  }

  /** Menjalankan `work` dalam antrean household, lalu mengembalikan keadaan barang sesudahnya. */
  private async save(
    member: HouseholdMember,
    work: (tx: Prisma.TransactionClient, member: HouseholdMember) => Promise<Item>,
  ) {
    try {
      return await inHousehold(this.prisma, member, async (tx, member) => {
        const { id } = await work(tx, member);
        return toView(
          await tx.item.findUniqueOrThrow({ where: { id }, include: details }),
          member,
        );
      });
    } catch (error) {
      // Satu-satunya index unik yang bisa dilanggar di sini adalah nama barang.
      if (!isUniqueViolation(error)) throw error;
      throw new AppError(409, 'ITEM_NAME_TAKEN', 'Sudah ada barang dengan nama ini.');
    }
  }

  private async find(tx: Prisma.TransactionClient, member: HouseholdMember, id: string) {
    const item = isUUID(id)
      ? await tx.item.findFirst({ where: { id, ...visibleItems(member) } })
      : null;
    if (!item) throw itemNotFound();
    return item;
  }

  private async findEditable(tx: Prisma.TransactionClient, member: HouseholdMember, id: string) {
    const item = await this.find(tx, member, id);
    if (!canEdit(item, member)) {
      throw new AppError(403, 'FORBIDDEN', 'Hanya penambah barang atau owner yang bisa melakukan ini.');
    }
    return item;
  }

  create(member: HouseholdMember, dto: CreateItemDto) {
    const tracking = mergeTracking({ quantity: null, unit: null, lowThreshold: null }, dto);
    const tracked = tracking.quantity !== null;
    if (tracked && dto.status) {
      throw validationError({ status: 'Status dihitung dari jumlah, jangan dikirim.' });
    }
    if (!tracked && !dto.status) throw validationError({ status: 'Status wajib diisi.' });

    return this.save(member, (tx) =>
      createItem(tx, member.userId, {
        householdId: member.householdId,
        name: dto.name,
        categoryId: dto.categoryId,
        iconKey: dto.iconKey,
        ownerUserId: dto.isPersonal ? member.userId : null,
        status: dto.status ?? 'aman',
        ...tracking,
      }),
    );
  }

  update(member: HouseholdMember, id: string, dto: UpdateItemDto) {
    const { isPersonal, status, name, categoryId, iconKey } = dto;
    return this.save(member, async (tx, member) => {
      const item = await this.findEditable(tx, member, id);
      const toPersonal = isPersonal === true && item.ownerUserId === null;
      if (toPersonal && item.createdBy !== member.userId) {
        throw new AppError(403, 'FORBIDDEN', 'Hanya penambah barang yang bisa menjadikannya pribadi.');
      }
      if (status && item.quantity !== null) throw itemIsTracked();
      const tracking = mergeTracking(item, dto);
      if (status && tracking.quantity !== null) {
        throw validationError({ status: 'Status dihitung dari jumlah, jangan dikirim.' });
      }

      const updated = await updateItem(tx, member.userId, item, {
        name,
        categoryId,
        iconKey,
        status,
        ownerUserId: isPersonal === undefined ? undefined : isPersonal ? member.userId : null,
        ...tracking,
      });
      if (toPersonal) {
        await tx.shoppingListEntry.updateMany({
          where: { itemId: id, claimedBy: { not: member.userId } },
          data: { claimedBy: null },
        });
      }
      return updated;
    });
  }

  setStatus(member: HouseholdMember, id: string, status: ItemStatus) {
    return this.save(member, async (tx, member) => {
      const item = await this.find(tx, member, id);
      if (item.quantity !== null) throw itemIsTracked();
      return updateItem(tx, member.userId, item, { status });
    });
  }

  setQuantity(member: HouseholdMember, id: string, quantity: number) {
    return this.save(member, async (tx, member) => {
      const item = await this.find(tx, member, id);
      if (item.quantity === null) throw itemNotTracked();
      return updateItem(tx, member.userId, item, { quantity });
    });
  }

  /** "-1 Pakai". */
  use(member: HouseholdMember, id: string) {
    return this.save(member, async (tx, member) => {
      const item = await this.find(tx, member, id);
      if (item.quantity === null) throw itemNotTracked();
      if (item.quantity === 0) {
        throw new AppError(409, 'OUT_OF_STOCK', 'Stoknya sudah habis.');
      }
      return updateItem(tx, member.userId, item, { quantity: item.quantity - 1 });
    });
  }

  remove(member: HouseholdMember, id: string) {
    return inHousehold(this.prisma, member, async (tx, member) => {
      const item = await this.findEditable(tx, member, id);
      await tx.item.delete({ where: { id: item.id } });
    });
  }
}
