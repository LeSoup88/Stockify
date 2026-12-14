import {
  CanActivate,
  createParamDecorator,
  ExecutionContext,
  Injectable,
  SetMetadata,
} from '@nestjs/common';
import { Reflector } from '@nestjs/core';
import { isUUID } from 'class-validator';
import type { HouseholdMember } from '../generated/prisma/client.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { AppError } from './app-error.js';
import type { AuthRequest } from './auth.guard.js';

const OWNER_ONLY = 'ownerOnly';
export const OwnerOnly = () => SetMetadata(OWNER_ONLY, true);

type MemberRequest = AuthRequest & { membership: HouseholdMember };

export const Membership = createParamDecorator(
  (_: unknown, context: ExecutionContext) =>
    context.switchToHttp().getRequest<MemberRequest>().membership,
);

/** Bukan anggota dan tidak ada dijawab sama, supaya keberadaannya tidak terungkap. */
export const householdNotFound = () =>
  new AppError(404, 'HOUSEHOLD_NOT_FOUND', 'Household tidak ditemukan.');

/** Untuk semua endpoint `households/:h`: hanya anggota aktif. */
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
    const membership = await this.prisma.householdMember.findFirst({
      where: { householdId, userId: request.user.id, leftAt: null },
    });
    if (!membership) throw householdNotFound();

    const ownerOnly = this.reflector.get<boolean>(OWNER_ONLY, context.getHandler());
    if (ownerOnly && membership.role !== 'owner') {
      throw new AppError(403, 'FORBIDDEN', 'Hanya owner yang bisa melakukan ini.');
    }
    request.membership = membership;
    return true;
  }
}
