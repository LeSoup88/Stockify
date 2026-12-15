import { ApiTags } from '@nestjs/swagger';
import { Controller, Get } from '@nestjs/common';
import { PrismaService } from '../prisma/prisma.service.js';
import { AVATARS, ICONS, SUGGESTIONS, UNITS } from './catalog.js';

@ApiTags('Katalog')
@Controller('catalog')
export class CatalogController {
  constructor(private readonly prisma: PrismaService) {}

  @Get()
  async get() {
    const categories = await this.prisma.category.findMany({ orderBy: { id: 'asc' } });
    return { categories, units: UNITS, icons: ICONS, avatars: AVATARS, suggestions: SUGGESTIONS };
  }
}
