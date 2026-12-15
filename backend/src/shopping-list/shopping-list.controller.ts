import { ApiTags } from '@nestjs/swagger';
import { Body, Controller, Delete, Get, HttpCode, Param, Post, UseGuards } from '@nestjs/common';
import { HouseholdGuard, Membership } from '../common/household.guard.js';
import type { HouseholdMember } from '../generated/prisma/client.js';
import { CreateEntryDto } from './dto.js';
import { ShoppingListService } from './shopping-list.service.js';

@ApiTags('Shopping List')
@Controller('households/:h/shopping-list')
@UseGuards(HouseholdGuard)
export class ShoppingListController {
  constructor(private readonly shoppingList: ShoppingListService) {}

  /** Entri Shopping List: barang bersama, entri bebas, dan barang pribadi sendiri. */
  @Get()
  list(@Membership() member: HouseholdMember) {
    return this.shoppingList.list(member);
  }

  /** Tambah entri (itemId atau name). */
  @Post()
  create(@Membership() member: HouseholdMember, @Body() body: CreateEntryDto) {
    return this.shoppingList.create(member, body);
  }

  /** Hapus entri. */
  @Delete(':id')
  @HttpCode(204)
  async remove(@Membership() member: HouseholdMember, @Param('id') id: string) {
    await this.shoppingList.remove(member, id);
  }

  /** Klaim entri ("Aku yang beli"). */
  @Post(':id/claim')
  @HttpCode(200)
  claim(@Membership() member: HouseholdMember, @Param('id') id: string) {
    return this.shoppingList.claim(member, id);
  }

  /** Batalkan klaim. */
  @Delete(':id/claim')
  unclaim(@Membership() member: HouseholdMember, @Param('id') id: string) {
    return this.shoppingList.unclaim(member, id);
  }
}
