import { ApiTags } from '@nestjs/swagger';
import {
  Body,
  Controller,
  Delete,
  Get,
  HttpCode,
  Param,
  Post,
  Query,
  UseGuards,
} from '@nestjs/common';
import { AllowFormer, HouseholdGuard, Membership } from '../common/household.guard.js';
import type { HouseholdMember } from '../generated/prisma/client.js';
import { CreatePurchaseDto, PurchasePageDto } from './dto.js';
import { PurchasesService } from './purchases.service.js';

@ApiTags('Pembelian')
@Controller('households/:h/purchases')
@UseGuards(HouseholdGuard)
export class PurchasesController {
  constructor(private readonly purchases: PurchasesService) {}

  /** Riwayat pembelian, 20 per halaman, beserta ringkasan bulan ini. */
  @Get()
  list(@Membership() member: HouseholdMember, @Query() { page }: PurchasePageDto) {
    return this.purchases.list(member, page);
  }

  /** Catat pembelian dan bagi tagihannya. Stok dan Shopping List ikut berubah. Mengirim id yang sama dua kali tidak membuat struk ganda. */
  @Post()
  create(@Membership() member: HouseholdMember, @Body() body: CreatePurchaseDto) {
    return this.purchases.create(member, body);
  }

  /** Detail pembelian. Barang pribadi orang lain disamarkan. */
  @Get(':id')
  @AllowFormer()
  get(@Membership() member: HouseholdMember, @Param('id') id: string) {
    return this.purchases.get(member, id);
  }

  /** Hapus pembelian; stok dan saldo dikembalikan. */
  @Delete(':id')
  @HttpCode(204)
  async remove(@Membership() member: HouseholdMember, @Param('id') id: string) {
    await this.purchases.remove(member, id);
  }
}
