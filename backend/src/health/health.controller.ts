import { ApiTags } from '@nestjs/swagger';
import { Controller, Get } from '@nestjs/common';
import { Public } from '../common/auth.guard.js';
import { PrismaService } from '../prisma/prisma.service.js';

@ApiTags('Kesehatan')
@Public()
@Controller('health')
export class HealthController {
  constructor(private readonly prisma: PrismaService) {}

  /** Ikut menyentuh database, jadi "ok" berarti server dan database siap. */
  @Get()
  async check() {
    await this.prisma.$queryRaw`SELECT 1`;
    return { status: 'ok' };
  }
}
