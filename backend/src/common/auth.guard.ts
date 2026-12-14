import {
  CanActivate,
  createParamDecorator,
  ExecutionContext,
  Injectable,
  SetMetadata,
} from '@nestjs/common';
import { Reflector } from '@nestjs/core';
import { JwtService } from '@nestjs/jwt';
import type { Request } from 'express';
import type { User } from '../generated/prisma/client.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { AppError } from './app-error.js';

const PUBLIC = 'isPublic';

/** Endpoint tanpa login. Semua endpoint lain otomatis butuh token. */
export const Public = () => SetMetadata(PUBLIC, true);

export type AuthRequest = Request & { user: User };

export const CurrentUser = createParamDecorator(
  (_: unknown, context: ExecutionContext) =>
    context.switchToHttp().getRequest<AuthRequest>().user,
);

const unauthorized = () =>
  new AppError(401, 'UNAUTHORIZED', 'Silakan masuk lagi.');

@Injectable()
export class AuthGuard implements CanActivate {
  constructor(
    private readonly reflector: Reflector,
    private readonly jwt: JwtService,
    private readonly prisma: PrismaService,
  ) {}

  async canActivate(context: ExecutionContext) {
    const isPublic = this.reflector.getAllAndOverride<boolean>(PUBLIC, [
      context.getHandler(),
      context.getClass(),
    ]);
    if (isPublic) return true;

    const request = context.switchToHttp().getRequest<AuthRequest>();
    const [type, token] = request.headers.authorization?.split(' ') ?? [];
    if (type !== 'Bearer' || !token) throw unauthorized();

    let payload: { sub: string; v: number };
    try {
      payload = await this.jwt.verifyAsync(token);
    } catch {
      throw unauthorized();
    }
    // `v` tidak cocok = password sudah diganti, sesi lama batal.
    const user = await this.prisma.user.findUnique({ where: { id: payload.sub } });
    if (!user || user.tokenVersion !== payload.v) throw unauthorized();
    request.user = user;
    return true;
  }
}
