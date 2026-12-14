import { Body, Controller, Delete, Get, HttpCode, Param, Post, UseGuards } from '@nestjs/common';
import { HouseholdGuard, Membership } from '../common/household.guard.js';
import type { HouseholdMember } from '../generated/prisma/client.js';
import { CreateEntryDto } from './dto.js';
import { ShoppingListService } from './shopping-list.service.js';

@Controller('households/:h/shopping-list')
@UseGuards(HouseholdGuard)
export class ShoppingListController {
  constructor(private readonly shoppingList: ShoppingListService) {}

  @Get()
  list(@Membership() member: HouseholdMember) {
    return this.shoppingList.list(member);
  }

  @Post()
  create(@Membership() member: HouseholdMember, @Body() body: CreateEntryDto) {
    return this.shoppingList.create(member, body);
  }

  @Delete(':id')
  @HttpCode(204)
  async remove(@Membership() member: HouseholdMember, @Param('id') id: string) {
    await this.shoppingList.remove(member, id);
  }

  @Post(':id/claim')
  @HttpCode(200)
  claim(@Membership() member: HouseholdMember, @Param('id') id: string) {
    return this.shoppingList.claim(member, id);
  }

  @Delete(':id/claim')
  unclaim(@Membership() member: HouseholdMember, @Param('id') id: string) {
    return this.shoppingList.unclaim(member, id);
  }
}
