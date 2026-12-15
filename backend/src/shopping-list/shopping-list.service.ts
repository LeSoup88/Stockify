import { Injectable } from '@nestjs/common';
import { isUUID } from 'class-validator';
import { AppError } from '../common/app-error.js';
import { inHousehold } from '../common/household-lock.js';
import { validationError } from '../common/validation.js';
import type { HouseholdMember, Prisma } from '../generated/prisma/client.js';
import { itemNotFound, visibleItems } from '../items/items.service.js';
import { PrismaService } from '../prisma/prisma.service.js';
import type { CreateEntryDto } from './dto.js';

const details = { item: true, claimer: true } satisfies Prisma.ShoppingListEntryInclude;

type Entry = Prisma.ShoppingListEntryGetPayload<{ include: typeof details }>;

const claimerOf = ({ claimer }: Entry) =>
  claimer && { userId: claimer.id, name: claimer.name, avatarKey: claimer.avatarKey };

// Entri barang pribadi hanya terlihat oleh pemiliknya, jadi ia selalu boleh menghapusnya.
const canDelete = ({ createdBy, item }: Entry, { userId, role }: HouseholdMember) =>
  createdBy === userId || role === 'owner' || item?.ownerUserId === userId;

const toView = (entry: Entry, member: HouseholdMember) => ({
  id: entry.id,
  name: entry.item?.name ?? entry.name,
  item: entry.item && {
    id: entry.item.id,
    iconKey: entry.item.iconKey,
    status: entry.item.status,
    isPersonal: entry.item.ownerUserId !== null,
  },
  claimedBy: claimerOf(entry),
  canDelete: canDelete(entry, member),
});

/** Entri bebas, entri barang bersama, dan entri barang pribadi sendiri. */
const visibleEntries = (member: HouseholdMember) =>
  ({
    householdId: member.householdId,
    OR: [{ itemId: null }, { item: visibleItems(member) }],
  }) satisfies Prisma.ShoppingListEntryWhereInput;

@Injectable()
export class ShoppingListService {
  constructor(private readonly prisma: PrismaService) {}

  async list(member: HouseholdMember) {
    const entries = await this.prisma.shoppingListEntry.findMany({
      where: visibleEntries(member),
      include: details,
      orderBy: [{ createdAt: 'asc' }, { id: 'asc' }],
    });
    return entries.map((entry) => toView(entry, member));
  }

  async create(member: HouseholdMember, { itemId, name }: CreateEntryDto) {
    if ((itemId === undefined) === (name === undefined)) {
      throw validationError({ name: 'Pilih barang atau ketik nama, salah satu saja.' });
    }
    return inHousehold(this.prisma, member, async (tx, member) => {
      if (itemId) {
        const item = await tx.item.findFirst({
          where: { id: itemId, ...visibleItems(member) },
          include: { shoppingListEntries: true },
        });
        if (!item) throw itemNotFound();
        if (item.shoppingListEntries.length > 0) {
          throw new AppError(409, 'ENTRY_ALREADY_EXISTS', `${item.name} sudah ada di Shopping List.`);
        }
      }
      const entry = await tx.shoppingListEntry.create({
        data: { householdId: member.householdId, itemId, name, createdBy: member.userId },
        include: details,
      });
      return toView(entry, member);
    });
  }

  /** Menjalankan `work` pada entri yang boleh dilihat, di dalam antrean household. */
  private withEntry<T>(
    member: HouseholdMember,
    id: string,
    work: (tx: Prisma.TransactionClient, entry: Entry, member: HouseholdMember) => Promise<T>,
  ) {
    return inHousehold(this.prisma, member, async (tx, member) => {
      const entry = isUUID(id)
        ? await tx.shoppingListEntry.findFirst({
            where: { id, ...visibleEntries(member) },
            include: details,
          })
        : null;
      if (!entry) throw new AppError(404, 'ENTRY_NOT_FOUND', 'Entri ini sudah tidak ada di daftar.');
      return work(tx, entry, member);
    });
  }

  remove(member: HouseholdMember, id: string) {
    return this.withEntry(member, id, async (tx, entry, member) => {
      if (!canDelete(entry, member)) {
        throw new AppError(403, 'FORBIDDEN', 'Hanya yang menambahkan atau owner yang bisa menghapus ini.');
      }
      await tx.shoppingListEntry.delete({ where: { id } });
    });
  }

  private async setClaimer(
    tx: Prisma.TransactionClient,
    member: HouseholdMember,
    id: string,
    claimedBy: string | null,
  ) {
    const entry = await tx.shoppingListEntry.update({
      where: { id },
      data: { claimedBy },
      include: details,
    });
    return toView(entry, member);
  }

  /** Mengklaim ulang klaim sendiri tidak dianggap salah, supaya aman jika terkirim dua kali. */
  claim(member: HouseholdMember, id: string) {
    return this.withEntry(member, id, async (tx, entry, member) => {
      const claimedBy = claimerOf(entry);
      if (claimedBy && claimedBy.userId !== member.userId) {
        throw new AppError(409, 'ALREADY_CLAIMED', `${claimedBy.name} sudah akan membeli ini.`, {
          claimedBy,
        });
      }
      return this.setClaimer(tx, member, id, member.userId);
    });
  }

  unclaim(member: HouseholdMember, id: string) {
    return this.withEntry(member, id, async (tx, entry, member) => {
      if (entry.claimedBy && entry.claimedBy !== member.userId) {
        throw new AppError(403, 'FORBIDDEN', 'Hanya pengklaimnya yang bisa melepas klaim.');
      }
      return this.setClaimer(tx, member, id, null);
    });
  }
}
