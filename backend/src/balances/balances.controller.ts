import { ApiTags } from '@nestjs/swagger';
import { Controller, Get, Param, UseGuards } from '@nestjs/common';
import { AllowFormer, HouseholdGuard, Membership } from '../common/household.guard.js';
import type { HouseholdMember } from '../generated/prisma/client.js';
import { BalancesService } from './balances.service.js';

@ApiTags('Saldo')
@Controller('households/:h/balances')
@UseGuards(HouseholdGuard)
@AllowFormer()
export class BalancesController {
  constructor(private readonly balances: BalancesService) {}

  /** Ringkasan piutang dan utang saya per orang, beserta pengajuan pelunasan yang menunggu. */
  @Get()
  list(@Membership() member: HouseholdMember) {
    return this.balances.list(member);
  }

  /** Saldo, riwayat tagihan, dan pelunasan dengan satu orang. */
  @Get(':userId')
  get(@Membership() member: HouseholdMember, @Param('userId') userId: string) {
    return this.balances.get(member, userId);
  }
}
