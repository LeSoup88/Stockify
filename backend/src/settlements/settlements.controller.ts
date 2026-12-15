import {
  Body,
  Controller,
  Delete,
  HttpCode,
  Param,
  Post,
  UseGuards,
  UseInterceptors,
} from '@nestjs/common';
import { NoFilesInterceptor } from '@nestjs/platform-express';
import { HouseholdGuard, Membership } from '../common/household.guard.js';
import type { HouseholdMember } from '../generated/prisma/client.js';
import { CreateSettlementDto, RejectSettlementDto } from './dto.js';
import { SettlementsService } from './settlements.service.js';

@Controller('households/:h/settlements')
@UseGuards(HouseholdGuard)
export class SettlementsController {
  constructor(private readonly settlements: SettlementsService) {}

  /** Multipart sejak awal, supaya bukti transfer (tahap 7) cukup menambah satu bagian `proof`. */
  @Post()
  @UseInterceptors(NoFilesInterceptor())
  create(@Membership() member: HouseholdMember, @Body() body: CreateSettlementDto) {
    return this.settlements.create(member, body);
  }

  @Post(':id/confirm')
  @HttpCode(200)
  confirm(@Membership() member: HouseholdMember, @Param('id') id: string) {
    return this.settlements.respond(member, id, null);
  }

  @Post(':id/reject')
  @HttpCode(200)
  reject(
    @Membership() member: HouseholdMember,
    @Param('id') id: string,
    @Body() { reason }: RejectSettlementDto,
  ) {
    return this.settlements.respond(member, id, reason);
  }

  @Delete(':id')
  @HttpCode(204)
  async cancel(@Membership() member: HouseholdMember, @Param('id') id: string) {
    await this.settlements.cancel(member, id);
  }
}
