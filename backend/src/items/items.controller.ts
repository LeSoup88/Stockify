import {
  Body,
  Controller,
  Delete,
  Get,
  HttpCode,
  Param,
  Patch,
  Post,
  UseGuards,
} from '@nestjs/common';
import { HouseholdGuard, Membership } from '../common/household.guard.js';
import type { HouseholdMember } from '../generated/prisma/client.js';
import { CreateItemDto, UpdateItemDto } from './dto.js';
import { ItemsService } from './items.service.js';

@Controller('households/:h/items')
@UseGuards(HouseholdGuard)
export class ItemsController {
  constructor(private readonly items: ItemsService) {}

  @Get()
  list(@Membership() member: HouseholdMember) {
    return this.items.list(member);
  }

  @Post()
  create(@Membership() member: HouseholdMember, @Body() body: CreateItemDto) {
    return this.items.create(member, body);
  }

  @Patch(':id')
  update(
    @Membership() member: HouseholdMember,
    @Param('id') id: string,
    @Body() body: UpdateItemDto,
  ) {
    return this.items.update(member, id, body);
  }

  @Delete(':id')
  @HttpCode(204)
  async remove(@Membership() member: HouseholdMember, @Param('id') id: string) {
    await this.items.remove(member, id);
  }
}
