import { ApiTags } from '@nestjs/swagger';
import { Body, Controller, Get, HttpCode, Patch, Post, Req } from '@nestjs/common';
import type { Request } from 'express';
import { CurrentUser, Public } from '../common/auth.guard.js';
import { clientIp } from '../common/client-ip.js';
import type { User } from '../generated/prisma/client.js';
import { AuthService } from './auth.service.js';
import { ChangePasswordDto, LoginDto, RegisterDto, UpdateMeDto } from './dto.js';

@ApiTags('Akun')
@Controller()
export class AuthController {
  constructor(private readonly auth: AuthService) {}

  /** Daftar akun baru. Mengembalikan token login. */
  @Public()
  @Post('auth/register')
  register(@Body() body: RegisterDto) {
    return this.auth.register(body);
  }

  /** Masuk dengan email dan password. Dibatasi jumlah percobaan gagalnya. */
  @Public()
  @Post('auth/login')
  @HttpCode(200)
  login(@Body() body: LoginDto, @Req() req: Request) {
    return this.auth.login(body, clientIp(req));
  }

  /** Profil sendiri, household aktif, dan household lama yang saldonya belum selesai. */
  @Get('me')
  me(@CurrentUser() user: User) {
    return this.auth.me(user);
  }

  /** Ubah nama atau avatar. */
  @Patch('me')
  update(@CurrentUser() user: User, @Body() body: UpdateMeDto) {
    return this.auth.update(user, body);
  }

  /** Ganti password. Token di HP lain batal, token baru dikembalikan. */
  @Post('me/password')
  @HttpCode(200)
  changePassword(@CurrentUser() user: User, @Body() body: ChangePasswordDto) {
    return this.auth.changePassword(user, body);
  }
}
