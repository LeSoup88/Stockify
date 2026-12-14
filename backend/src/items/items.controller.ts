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

  @Put(':id/status')
  setStatus(
    @Membership() member: HouseholdMember,
    @Param('id') id: string,
    @Body() body: StatusDto,
  ) {
    return this.items.setStatus(member, id, body.status);
  }

  @Put(':id/quantity')
  setQuantity(
    @Membership() member: HouseholdMember,
    @Param('id') id: string,
    @Body() body: QuantityDto,
  ) {
    return this.items.setQuantity(member, id, body.quantity);
  }

  @Post(':id/use')
  @HttpCode(200)
  use(@Membership() member: HouseholdMember, @Param('id') id: string) {
    return this.items.use(member, id);
  }

  @Delete(':id')
  @HttpCode(204)
  async remove(@Membership() member: HouseholdMember, @Param('id') id: string) {
    await this.items.remove(member, id);
  }
}
