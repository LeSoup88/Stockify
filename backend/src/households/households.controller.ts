import { ApiTags } from '@nestjs/swagger';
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
import { CurrentUser } from '../common/auth.guard.js';
import { HouseholdGuard, Membership, OwnerOnly } from '../common/household.guard.js';
import type { HouseholdMember, User } from '../generated/prisma/client.js';
import { HouseholdNameDto, JoinDto, TransferOwnerDto } from './dto.js';
import { HouseholdsService } from './households.service.js';

@ApiTags('Household')
@Controller('households')
export class HouseholdsController {
  constructor(private readonly households: HouseholdsService) {}

  /** Buat household; pembuatnya menjadi owner. Barang awal dibuat dari template. */
  @Post()
  create(@CurrentUser() user: User, @Body() body: HouseholdNameDto) {
    return this.households.create(user.id, body.name);
  }

  /** Bergabung dengan kode undangan 6 karakter. */
  @Post('join')
  @HttpCode(200)
  join(@CurrentUser() user: User, @Body() body: JoinDto) {
    return this.households.join(user.id, body.inviteCode);
  }

  /** Nama, kode undangan, dan anggota aktif. */
  @Get(':h')
  @UseGuards(HouseholdGuard)
  get(@Membership() member: HouseholdMember) {
    return this.households.get(member.householdId);
  }

  /** Ganti nama household (owner). */
  @Patch(':h')
  @UseGuards(HouseholdGuard)
  @OwnerOnly()
  rename(@Membership() member: HouseholdMember, @Body() body: HouseholdNameDto) {
    return this.households.rename(member, body.name);
  }

  /** Buat kode undangan baru (owner). */
  @Post(':h/invite-code')
  @HttpCode(200)
  @UseGuards(HouseholdGuard)
  @OwnerOnly()
  resetInviteCode(@Membership() member: HouseholdMember) {
    return this.households.resetInviteCode(member);
  }

  /** Hapus household beserta isinya (owner; semua saldo harus nol). */
  @Delete(':h')
  @HttpCode(204)
  @UseGuards(HouseholdGuard)
  @OwnerOnly()
  async remove(@Membership() member: HouseholdMember) {
    await this.households.remove(member);
  }

  /** Keluar dari household. Anggota terakhir yang keluar menghapus household. */
  @Post(':h/leave')
  @HttpCode(204)
  @UseGuards(HouseholdGuard)
  async leave(@Membership() member: HouseholdMember) {
    await this.households.leave(member);
  }

  /** Serahkan peran owner ke anggota lain (owner). */
  @Post(':h/transfer-owner')
  @HttpCode(204)
  @UseGuards(HouseholdGuard)
  @OwnerOnly()
  async transferOwner(@Membership() member: HouseholdMember, @Body() { userId }: TransferOwnerDto) {
    await this.households.transferOwner(member, userId);
  }

  /** Keluarkan anggota (owner). Barang pribadinya dihapus dan kode undangan diganti. */
  @Delete(':h/members/:userId')
  @HttpCode(204)
  @UseGuards(HouseholdGuard)
  @OwnerOnly()
  async removeMember(@Membership() member: HouseholdMember, @Param('userId') userId: string) {
    await this.households.removeMember(member, userId);
  }
}
