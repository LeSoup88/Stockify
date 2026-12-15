import {
  CanActivate,
  createParamDecorator,
  ExecutionContext,
  Injectable,
  SetMetadata,
} from '@nestjs/common';
import { Reflector } from '@nestjs/core';
import { isUUID } from 'class-validator';
import { openMatter } from '../balances/open-balances.js';
import type { HouseholdMember, Prisma } from '../generated/prisma/client.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { AppError } from './app-error.js';
import type { AuthRequest } from './auth.guard.js';

const OWNER_ONLY = 'ownerOnly';
export const OwnerOnly = () => SetMetadata(OWNER_ONLY, true);

const ALLOW_FORMER = 'allowFormer';
/** Aktif+ (API.md): juga mantan anggota yang urusan uangnya belum selesai (B22). */
export const AllowFormer = () => SetMetadata(ALLOW_FORMER, true);

type MemberRequest = AuthRequest & { membership: HouseholdMember };

export const Membership = createParamDecorator(
  (_: unknown, context: ExecutionContext) =>
    context.switchToHttp().getRequest<MemberRequest>().membership,
);

/** Bukan anggota dan tidak ada dijawab sama, supaya keberadaannya tidak terungkap. */
export const householdNotFound = () =>
  new AppError(404, 'HOUSEHOLD_NOT_FOUND', 'Household tidak ditemukan.');

export const assertOwner = ({ role }: HouseholdMember) => {
  if (role !== 'owner') throw new AppError(403, 'FORBIDDEN', 'Hanya owner yang bisa melakukan ini.');
};

/** Keanggotaan aktif pengguna, atau yang terakhir jika `allowFormer`. Selain itu `HOUSEHOLD_NOT_FOUND`. */
export async function findMember(
  db: Prisma.TransactionClient,
  householdId: string,
  userId: string,
  allowFormer = false,
) {
  const active = await db.householdMember.findFirst({ where: { householdId, userId, leftAt: null } });
  if (active) return active;
  const former = allowFormer
    ? await db.householdMember.findFirst({ where: { householdId, userId }, orderBy: { leftAt: 'desc' } })
    : null;
  if (!former || !(await openMatter(db, householdId, userId))) throw householdNotFound();
  return former;
}

/** Untuk semua endpoint `households/:h`: hanya anggota aktif, kecuali bertanda `AllowFormer`. */
@Injectable()
export class HouseholdGuard implements CanActivate {
  constructor(
    private readonly reflector: Reflector,
    private readonly prisma: PrismaService,
  ) {}

  async canActivate(context: ExecutionContext) {
    const request = context.switchToHttp().getRequest<MemberRequest>();
    const householdId = request.params.h;
    if (typeof householdId !== 'string' || !isUUID(householdId)) {
      throw householdNotFound();
    }
    const allowFormer = this.reflector.getAllAndOverride<boolean>(ALLOW_FORMER, [
      context.getHandler(),
      context.getClass(),
    ]);
    const membership = await findMember(this.prisma, householdId, request.user.id, allowFormer);
    if (this.reflector.get<boolean>(OWNER_ONLY, context.getHandler())) assertOwner(membership);
    request.membership = membership;
    return true;
  }
}
