import { randomInt } from 'node:crypto';
import { Injectable } from '@nestjs/common';
import { isUUID } from 'class-validator';
import { openHouseholdMatter, openMatter, type OpenMatter } from '../balances/open-balances.js';
import { TEMPLATE_ITEMS } from '../catalog/catalog.js';
import { AppError } from '../common/app-error.js';
import { assertOwner } from '../common/household.guard.js';
import { inHousehold } from '../common/household-lock.js';
import { isUniqueViolation } from '../common/prisma-errors.js';
import { hitRateLimit } from '../common/rate-limit.js';
import type { HouseholdMember, Prisma } from '../generated/prisma/client.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { StorageService } from '../storage/storage.service.js';
import { INVITE_ALPHABET } from './dto.js';

export const MAX_MEMBERS = 20;

const newInviteCode = () =>
  Array.from({ length: 6 }, () => INVITE_ALPHABET[randomInt(INVITE_ALPHABET.length)]).join('');

const alreadyInHousehold = () =>
  new AppError(409, 'ALREADY_IN_HOUSEHOLD', 'Kamu sudah punya household.');

const invalidCode = () =>
  new AppError(404, 'INVALID_INVITE_CODE', 'Kode undangan salah atau sudah diganti.');

/** Urusan uang harus selesai dulu (B8, B21). */
function assertSettled(matter: OpenMatter, whose: string) {
  if (matter === 'balance') {
    throw new AppError(409, 'BALANCE_NOT_ZERO', `Masih ada saldo ${whose} yang belum lunas.`);
  }
  if (matter === 'pending') {
    throw new AppError(409, 'PENDING_SETTLEMENT_EXISTS', `Masih ada pengajuan pelunasan ${whose} yang menunggu.`);
  }
}

@Injectable()
export class HouseholdsService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly storage: StorageService,
  ) {}

  private async assertNoHousehold(userId: string) {
    const active = await this.prisma.householdMember.findFirst({
      where: { userId, leftAt: null },
    });
    if (active) throw alreadyInHousehold();
  }

  async get(householdId: string) {
    const household = await this.prisma.household.findUniqueOrThrow({
      where: { id: householdId },
      include: {
        members: {
          where: { leftAt: null },
          include: { user: true },
          orderBy: { joinedAt: 'asc' },
        },
      },
    });
    return {
      id: household.id,
      name: household.name,
      inviteCode: household.inviteCode,
      members: household.members.map(({ user, role, joinedAt }) => ({
        userId: user.id,
        name: user.name,
        avatarKey: user.avatarKey,
        role,
        joinedAt,
      })),
    };
  }

  /** Kode undangan acak bisa bentrok (sangat jarang), jadi dicoba ulang dengan kode lain. */
  private async withNewCode<T>(save: (inviteCode: string) => Promise<T>) {
    for (let attempt = 1; ; attempt++) {
      try {
        return await save(newInviteCode());
      } catch (error) {
        if (!isUniqueViolation(error) || attempt === 3) throw error;
      }
    }
  }

  async create(userId: string, name: string) {
    await this.assertNoHousehold(userId);
    try {
      const { id } = await this.withNewCode((inviteCode) =>
        // Nested create = satu transaksi: household, owner, dan template barang.
        this.prisma.household.create({
          data: {
            name,
            inviteCode,
            members: { create: { userId, role: 'owner' } },
            items: {
              create: TEMPLATE_ITEMS.map((item) => ({
                ...item,
                status: 'aman' as const,
                createdBy: userId,
              })),
            },
          },
        }),
      );
      return this.get(id);
    } catch (error) {
      // Dua request bersamaan: index "satu household aktif" yang menang.
      if (isUniqueViolation(error)) await this.assertNoHousehold(userId);
      throw error;
    }
  }

  async join(userId: string, inviteCode: string) {
    await this.assertNoHousehold(userId);
    await hitRateLimit(this.prisma, `invite:${userId}`, 10, 60 * 60);
    const found = await this.prisma.household.findUnique({ where: { inviteCode } });
    if (!found) throw invalidCode();

    try {
      await this.prisma.$transaction(async (tx) => {
        // Antre per household (ERD): batas 20 anggota tidak bisa ditembus bersamaan.
        const locked = await tx.$queryRaw<{ invite_code: string }[]>`
          SELECT invite_code FROM households WHERE id = ${found.id}::uuid FOR UPDATE`;
        if (locked[0]?.invite_code !== inviteCode) throw invalidCode();
        const members = await tx.householdMember.count({
          where: { householdId: found.id, leftAt: null },
        });
        if (members >= MAX_MEMBERS) {
          throw new AppError(409, 'HOUSEHOLD_FULL', `Household sudah penuh (${MAX_MEMBERS} anggota).`);
        }
        await tx.householdMember.create({
          data: { householdId: found.id, userId, role: 'member' },
        });
      });
    } catch (error) {
      if (isUniqueViolation(error)) throw alreadyInHousehold();
      throw error;
    }
    return this.get(found.id);
  }

  /** Aksi owner di dalam antrean. Perannya diperiksa lagi, karena bisa berpindah selama menunggu. */
  private asOwner<T>(member: HouseholdMember, work: (tx: Prisma.TransactionClient) => Promise<T>) {
    return inHousehold(this.prisma, member, (tx, current) => {
      assertOwner(current);
      return work(tx);
    });
  }

  async rename(member: HouseholdMember, name: string) {
    const { householdId: id } = member;
    await this.asOwner(member, (tx) => tx.household.update({ where: { id }, data: { name } }));
    return this.get(id);
  }

  async resetInviteCode(member: HouseholdMember) {
    const { inviteCode } = await this.withNewCode((inviteCode) =>
      this.asOwner(member, (tx) =>
        tx.household.update({ where: { id: member.householdId }, data: { inviteCode } }),
      ),
    );
    return { inviteCode };
  }

  /** Semua isinya ikut terhapus lewat CASCADE (ERD). Mengembalikan file bukti yang harus dihapus setelah transaksi. */
  private async destroy(tx: Prisma.TransactionClient, householdId: string) {
    assertSettled(await openHouseholdMatter(tx, householdId), 'di household ini');
    const proofs = await tx.settlement.findMany({
      where: { householdId, proofPath: { not: null } },
      select: { proofPath: true },
    });
    await tx.household.delete({ where: { id: householdId } });
    return proofs.map(({ proofPath }) => proofPath!);
  }

  async remove(member: HouseholdMember) {
    await this.storage.remove(await this.asOwner(member, (tx) => this.destroy(tx, member.householdId)));
  }

  /** B9 dan B23: keanggotaan tetap tercatat, barang pribadi dihapus, klaim dilepas. */
  private async deactivate(tx: Prisma.TransactionClient, { id, householdId, userId }: HouseholdMember) {
    await tx.householdMember.update({ where: { id }, data: { leftAt: new Date() } });
    await tx.item.deleteMany({ where: { householdId, ownerUserId: userId } });
    await tx.shoppingListEntry.updateMany({
      where: { householdId, claimedBy: userId },
      data: { claimedBy: null },
    });
  }

  /** B8 dan B10. */
  async leave(member: HouseholdMember) {
    const proofs = await inHousehold(this.prisma, member, async (tx, current) => {
      const { householdId, userId, role } = current;
      const members = await tx.householdMember.count({ where: { householdId, leftAt: null } });
      if (members === 1) return this.destroy(tx, householdId);
      if (role === 'owner') {
        throw new AppError(409, 'OWNER_MUST_TRANSFER', 'Serahkan peran owner ke anggota lain dulu.');
      }
      assertSettled(await openMatter(tx, householdId, userId), 'milikmu');
      await this.deactivate(tx, current);
      return [];
    });
    await this.storage.remove(proofs);
  }

  /** Anggota aktif selain owner. */
  private async findOther(tx: Prisma.TransactionClient, householdId: string, userId: string) {
    const other = isUUID(userId)
      ? await tx.householdMember.findFirst({ where: { householdId, userId, role: 'member', leftAt: null } })
      : null;
    if (!other) throw new AppError(404, 'MEMBER_NOT_FOUND', 'Orang ini sudah bukan anggota household.');
    return other;
  }

  /** Boleh walaupun saldonya belum nol (B8). Kode undangan ikut diganti (B24). */
  async removeMember(member: HouseholdMember, userId: string) {
    if (userId === member.userId) {
      throw new AppError(409, 'CANNOT_REMOVE_SELF', 'Kamu tidak bisa mengeluarkan dirimu sendiri.');
    }
    const { householdId } = member;
    await this.withNewCode((inviteCode) =>
      this.asOwner(member, async (tx) => {
        await this.deactivate(tx, await this.findOther(tx, householdId, userId));
        await tx.household.update({ where: { id: householdId }, data: { inviteCode } });
      }),
    );
  }

  transferOwner(member: HouseholdMember, userId: string) {
    return this.asOwner(member, async (tx) => {
      const next = await this.findOther(tx, member.householdId, userId);
      // Owner lama diturunkan dulu: index hanya menerima satu owner aktif.
      await tx.householdMember.update({ where: { id: member.id }, data: { role: 'member' } });
      await tx.householdMember.update({ where: { id: next.id }, data: { role: 'owner' } });
    });
  }
}
