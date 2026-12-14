import { Body, Controller, Get, HttpCode, Patch, Post, Req } from '@nestjs/common';
import type { Request } from 'express';
import { CurrentUser, Public } from '../common/auth.guard.js';
import { clientIp } from '../common/client-ip.js';
import type { User } from '../generated/prisma/client.js';
import { AuthService } from './auth.service.js';
import { ChangePasswordDto, LoginDto, RegisterDto, UpdateMeDto } from './dto.js';

@Controller()
export class AuthController {
  constructor(private readonly auth: AuthService) {}

  @Public()
  @Post('auth/register')
  register(@Body() body: RegisterDto) {
    return this.auth.register(body);
  }

  @Public()
  @Post('auth/login')
  @HttpCode(200)
  login(@Body() body: LoginDto, @Req() req: Request) {
    return this.auth.login(body, clientIp(req));
  }

  @Get('me')
  me(@CurrentUser() user: User) {
    return this.auth.me(user);
  }

  @Patch('me')
  update(@CurrentUser() user: User, @Body() body: UpdateMeDto) {
    return this.auth.update(user, body);
  }

  @Post('me/password')
  @HttpCode(200)
  changePassword(@CurrentUser() user: User, @Body() body: ChangePasswordDto) {
    return this.auth.changePassword(user, body);
  }
}
