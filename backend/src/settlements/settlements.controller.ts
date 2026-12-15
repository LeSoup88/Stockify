import { ApiBody, ApiConsumes, ApiTags } from '@nestjs/swagger';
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

@ApiTags('Pelunasan')
@Controller('households/:h/settlements')
@UseGuards(HouseholdGuard)
@AllowFormer()
export class SettlementsController {
  constructor(private readonly settlements: SettlementsService) {}

  /** Ajukan pelunasan (multipart/form-data; bukti transfer opsional, JPG/PNG/WebP maks 4 MB). */
  @Post()
  @ApiConsumes('multipart/form-data')
  @ApiBody({
    schema: {
      type: 'object',
      required: ['id', 'toUserId', 'amount'],
      properties: {
        id: { type: 'string', format: 'uuid', description: 'Dibuat aplikasi; kiriman ulang dengan id sama tidak membuat pengajuan ganda.' },
        toUserId: { type: 'string', format: 'uuid' },
        amount: { type: 'integer', minimum: 1, description: 'Rupiah, paling banyak sisa utang.' },
        proof: { type: 'string', format: 'binary', description: 'Opsional. JPG, PNG, atau WebP, maksimal 4 MB.' },
      },
    },
  })
  @UseInterceptors(ProofUpload)
  create(
    @Membership() member: HouseholdMember,
    @Body() body: CreateSettlementDto,
    @UploadedFile() file?: { buffer: Buffer },
  ) {
    return this.settlements.create(member, body, file);
  }

  /** URL bukti transfer yang berlaku 5 menit (pembayar atau penerima). */
  @Get(':id/proof')
  proof(@Membership() member: HouseholdMember, @Param('id') id: string) {
    return this.settlements.proof(member, id);
  }

  /** Penerima mencatat uang yang sudah diterima, mis. tunai. Langsung dikonfirmasi. */
  /** Penerima mencatat pembayaran tunai; langsung terkonfirmasi. */
  @Post('cash')
  cash(@Membership() member: HouseholdMember, @Body() body: CashSettlementDto) {
    return this.settlements.cash(member, body);
  }

  /** Penerima mengonfirmasi pengajuan. */
  @Post(':id/confirm')
  @HttpCode(200)
  confirm(@Membership() member: HouseholdMember, @Param('id') id: string) {
    return this.settlements.respond(member, id, null);
  }

  /** Penerima menolak pengajuan dengan alasan. */
  @Post(':id/reject')
  @HttpCode(200)
  reject(
    @Membership() member: HouseholdMember,
    @Param('id') id: string,
    @Body() { reason }: RejectSettlementDto,
  ) {
    return this.settlements.respond(member, id, reason);
  }

  /** Pembayar membatalkan pengajuannya yang masih menunggu. */
  @Delete(':id')
  @HttpCode(204)
  async cancel(@Membership() member: HouseholdMember, @Param('id') id: string) {
    await this.settlements.cancel(member, id);
  }
}
