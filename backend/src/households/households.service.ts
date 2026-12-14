import { randomInt } from 'node:crypto';
import { Injectable } from '@nestjs/common';
import { TEMPLATE_ITEMS } from '../catalog/catalog.js';
import { AppError } from '../common/app-error.js';
import { isUniqueViolation } from '../common/prisma-errors.js';
import { hitRateLimit } from '../common/rate-limit.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { INVITE_ALPHABET } from './dto.js';

export const MAX_MEMBERS = 20;

const newInviteCode = () =>
  Array.from({ length: 6 }, () => INVITE_ALPHABET[randomInt(INVITE_ALPHABET.length)]).join('');

const alreadyInHousehold = () =>
  new AppError(409, 'ALREADY_IN_HOUSEHOLD', 'Kamu sudah punya household.');

const invalidCode = () =>
  new AppError(404, 'INVALID_INVITE_CODE', 'Kode undangan salah atau sudah diganti.');

@Injectable()
export class HouseholdsService {
  constructor(private readonly prisma: PrismaService) {}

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

  async rename(householdId: string, name: string) {
    await this.prisma.household.update({ where: { id: householdId }, data: { name } });
    return this.get(householdId);
  }

  async resetInviteCode(householdId: string) {
    const { inviteCode } = await this.withNewCode((inviteCode) =>
      this.prisma.household.update({ where: { id: householdId }, data: { inviteCode } }),
    );
    return { inviteCode };
  }
}
