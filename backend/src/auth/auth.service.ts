import { randomInt } from 'node:crypto';
import { Injectable } from '@nestjs/common';
import { JwtService } from '@nestjs/jwt';
import { compare, hash, hashSync } from 'bcryptjs';
import { openMatter } from '../balances/open-balances.js';
import { AVATARS } from '../catalog/catalog.js';
import { AppError } from '../common/app-error.js';
import { isUniqueViolation } from '../common/prisma-errors.js';
import { hitRateLimit } from '../common/rate-limit.js';
import type { User } from '../generated/prisma/client.js';
import { PrismaService } from '../prisma/prisma.service.js';
import type { ChangePasswordDto, LoginDto, RegisterDto, UpdateMeDto } from './dto.js';

const ROUNDS = 10;
// Dibandingkan saat email tidak ada, supaya lama jawabannya tidak membocorkan email terdaftar.
const DUMMY_HASH = hashSync('tidak-dipakai', ROUNDS);

const publicUser = ({ id, name, email, avatarKey }: User) => ({
  id,
  name,
  email,
  avatarKey,
});

const wrongCredentials = (message = 'Email atau password salah.') =>
  new AppError(401, 'INVALID_CREDENTIALS', message);

@Injectable()
export class AuthService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly jwt: JwtService,
  ) {}

  private async session(user: User) {
    const token = await this.jwt.signAsync({ sub: user.id, v: user.tokenVersion });
    return { token, user: publicUser(user) };
  }

  async register({ name, email, password }: RegisterDto) {
    try {
      const user = await this.prisma.user.create({
        data: {
          name,
          email,
          passwordHash: await hash(password, ROUNDS),
          avatarKey: AVATARS[randomInt(AVATARS.length)],
        },
      });
      return this.session(user);
    } catch (error) {
      if (!isUniqueViolation(error)) throw error;
      throw new AppError(409, 'EMAIL_TAKEN', 'Email ini sudah terdaftar.');
    }
  }

  /** B: gagal 5 kali per 15 menit per email + IP. Dihitung sebelum password diperiksa. */
  async login({ email, password }: LoginDto, ip: string) {
    const key = `login:${email}|${ip}`;
    await hitRateLimit(this.prisma, key, 5, 15 * 60);

    const user = await this.prisma.user.findUnique({ where: { email } });
    const matches = await compare(password, user?.passwordHash ?? DUMMY_HASH);
    if (!user || !matches) throw wrongCredentials();

    // Berhasil: hitungan diulang, jadi yang dibatasi hanya kegagalan.
    await this.prisma.rateLimit.deleteMany({ where: { key } });
    return this.session(user);
  }

  /** Household lama yang urusan uangnya belum selesai (B22), untuk kartu N2. */
  private async outstandingHouseholds(userId: string) {
    const former = await this.prisma.household.findMany({
      where: {
        members: { some: { userId, leftAt: { not: null } }, none: { userId, leftAt: null } },
      },
      select: { id: true, name: true },
      orderBy: { name: 'asc' },
    });
    const matters = await Promise.all(former.map(({ id }) => openMatter(this.prisma, id, userId)));
    return former.filter((_, i) => matters[i] !== null);
  }

  async me(user: User) {
    const membership = await this.prisma.householdMember.findFirst({
      where: { userId: user.id, leftAt: null },
      include: {
        household: {
          include: { _count: { select: { members: { where: { leftAt: null } } } } },
        },
      },
    });
    const outstandingHouseholds = await this.outstandingHouseholds(user.id);
    const memberCount = membership?.household._count.members ?? 0;
    return {
      user: publicUser(user),
      activeHousehold: membership && {
        id: membership.householdId,
        name: membership.household.name,
        role: membership.role,
        memberCount,
        // Tab Saldo hilang untuk pengguna solo, kecuali masih ada urusan di sini atau di household lama.
        showBalances:
          memberCount > 1 ||
          outstandingHouseholds.length > 0 || (await openMatter(this.prisma, membership.householdId, user.id)) !== null,
      },
      outstandingHouseholds,
    };
  }

  async update(user: User, data: UpdateMeDto) {
    const updated = await this.prisma.user.update({
      where: { id: user.id },
      data: { name: data.name, avatarKey: data.avatarKey },
    });
    return { user: publicUser(updated) };
  }

  async changePassword(user: User, { oldPassword, newPassword }: ChangePasswordDto) {
    if (!(await compare(oldPassword, user.passwordHash))) {
      throw wrongCredentials('Password lama salah.');
    }
    const updated = await this.prisma.user.update({
      where: { id: user.id },
      data: {
        passwordHash: await hash(newPassword, ROUNDS),
        tokenVersion: { increment: 1 },
      },
    });
    const { token } = await this.session(updated);
    return { token };
  }
}
