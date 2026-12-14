import { Body, Controller, Get, HttpCode, Patch, Post, UseGuards } from '@nestjs/common';
import { CurrentUser } from '../common/auth.guard.js';
import { HouseholdGuard, Membership, OwnerOnly } from '../common/household.guard.js';
import type { HouseholdMember, User } from '../generated/prisma/client.js';
import { HouseholdNameDto, JoinDto } from './dto.js';
import { HouseholdsService } from './households.service.js';

@Controller('households')
export class HouseholdsController {
  constructor(private readonly households: HouseholdsService) {}

  @Post()
  create(@CurrentUser() user: User, @Body() body: HouseholdNameDto) {
    return this.households.create(user.id, body.name);
  }

  @Post('join')
  @HttpCode(200)
  join(@CurrentUser() user: User, @Body() body: JoinDto) {
    return this.households.join(user.id, body.inviteCode);
  }

  @Get(':h')
  @UseGuards(HouseholdGuard)
  get(@Membership() member: HouseholdMember) {
    return this.households.get(member.householdId);
  }

  @Patch(':h')
  @UseGuards(HouseholdGuard)
  @OwnerOnly()
  rename(@Membership() member: HouseholdMember, @Body() body: HouseholdNameDto) {
    return this.households.rename(member.householdId, body.name);
  }

  @Post(':h/invite-code')
  @HttpCode(200)
  @UseGuards(HouseholdGuard)
  @OwnerOnly()
  resetInviteCode(@Membership() member: HouseholdMember) {
    return this.households.resetInviteCode(member.householdId);
  }
}
