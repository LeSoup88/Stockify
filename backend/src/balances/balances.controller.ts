import { Controller, Get, Param, UseGuards } from '@nestjs/common';
import { AllowFormer, HouseholdGuard, Membership } from '../common/household.guard.js';
import type { HouseholdMember } from '../generated/prisma/client.js';
import { BalancesService } from './balances.service.js';

@Controller('households/:h/balances')
@UseGuards(HouseholdGuard)
@AllowFormer()
export class BalancesController {
  constructor(private readonly balances: BalancesService) {}

  @Get()
  list(@Membership() member: HouseholdMember) {
    return this.balances.list(member);
  }

  @Get(':userId')
  get(@Membership() member: HouseholdMember, @Param('userId') userId: string) {
    return this.balances.get(member, userId);
  }
}
