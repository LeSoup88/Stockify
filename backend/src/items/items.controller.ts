import { ApiTags } from '@nestjs/swagger';
import {
  Body,
  Controller,
  Delete,
  Get,
  HttpCode,
  Param,
  Patch,
  Post,
  Put,
  UseGuards,
} from '@nestjs/common';
import { HouseholdGuard, Membership } from '../common/household.guard.js';
import type { HouseholdMember } from '../generated/prisma/client.js';
import { CreateItemDto, QuantityDto, StatusDto, UpdateItemDto } from './dto.js';
import { ItemsService } from './items.service.js';

@ApiTags('Barang')
@Controller('households/:h/items')
@UseGuards(HouseholdGuard)
export class ItemsController {
  constructor(private readonly items: ItemsService) {}

  /** Barang bersama dan barang pribadi milik sendiri. */
  @Get()
  list(@Membership() member: HouseholdMember) {
    return this.items.list(member);
  }

  /** Tambah barang. Dilacak jika quantity, unit, dan lowThreshold diisi; jika tidak, kirim status. */
  @Post()
  create(@Membership() member: HouseholdMember, @Body() body: CreateItemDto) {
    return this.items.create(member, body);
  }

  /** Ubah barang; semua field opsional. */
  @Patch(':id')
  update(
    @Membership() member: HouseholdMember,
    @Param('id') id: string,
    @Body() body: UpdateItemDto,
  ) {
    return this.items.update(member, id, body);
  }

  /** Ubah status barang yang tidak dilacak (aman, hampir_habis, habis). */
  @Put(':id/status')
  setStatus(
    @Membership() member: HouseholdMember,
    @Param('id') id: string,
    @Body() body: StatusDto,
  ) {
    return this.items.setStatus(member, id, body.status);
  }

  /** Koreksi jumlah barang yang dilacak. */
  @Put(':id/quantity')
  setQuantity(
    @Membership() member: HouseholdMember,
    @Param('id') id: string,
    @Body() body: QuantityDto,
  ) {
    return this.items.setQuantity(member, id, body.quantity);
  }

  /** Kurangi jumlah barang yang dilacak sebanyak satu ("-1 Pakai"). */
  @Post(':id/use')
  @HttpCode(200)
  use(@Membership() member: HouseholdMember, @Param('id') id: string) {
    return this.items.use(member, id);
  }

  /** Hapus barang dan entri belanjanya. */
  @Delete(':id')
  @HttpCode(204)
  async remove(@Membership() member: HouseholdMember, @Param('id') id: string) {
    await this.items.remove(member, id);
  }
}
