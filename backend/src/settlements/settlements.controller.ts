import {
  Body,
  Controller,
  Delete,
  Get,
  HttpCode,
  Param,
  Post,
  UploadedFile,
  UseGuards,
  UseInterceptors,
} from '@nestjs/common';
import { AllowFormer, HouseholdGuard, Membership } from '../common/household.guard.js';
import type { HouseholdMember } from '../generated/prisma/client.js';
import { CashSettlementDto, CreateSettlementDto, RejectSettlementDto } from './dto.js';
import { ProofUpload } from '../storage/proof-file.js';
import { SettlementsService } from './settlements.service.js';

@Controller('households/:h/settlements')
@UseGuards(HouseholdGuard)
@AllowFormer()
export class SettlementsController {
  constructor(private readonly settlements: SettlementsService) {}

  /** Multipart; bagian `proof` (gambar) boleh tidak ada. */
  @Post()
  @UseInterceptors(ProofUpload)
  create(
    @Membership() member: HouseholdMember,
    @Body() body: CreateSettlementDto,
    @UploadedFile() file?: { buffer: Buffer },
  ) {
    return this.settlements.create(member, body, file);
  }

  @Get(':id/proof')
  proof(@Membership() member: HouseholdMember, @Param('id') id: string) {
    return this.settlements.proof(member, id);
  }

  /** Penerima mencatat uang yang sudah diterima, mis. tunai. Langsung dikonfirmasi. */
  @Post('cash')
  cash(@Membership() member: HouseholdMember, @Body() body: CashSettlementDto) {
    return this.settlements.cash(member, body);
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
