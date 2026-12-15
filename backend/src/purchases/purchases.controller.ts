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

@Controller('households/:h/purchases')
@UseGuards(HouseholdGuard)
export class PurchasesController {
  constructor(private readonly purchases: PurchasesService) {}

  @Get()
  list(@Membership() member: HouseholdMember, @Query() { page }: PurchasePageDto) {
    return this.purchases.list(member, page);
  }

  @Post()
  create(@Membership() member: HouseholdMember, @Body() body: CreatePurchaseDto) {
    return this.purchases.create(member, body);
  }

  @Get(':id')
  @AllowFormer()
  get(@Membership() member: HouseholdMember, @Param('id') id: string) {
    return this.purchases.get(member, id);
  }

  @Delete(':id')
  @HttpCode(204)
  async remove(@Membership() member: HouseholdMember, @Param('id') id: string) {
    await this.purchases.remove(member, id);
  }
}
