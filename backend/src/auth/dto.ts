import { Transform } from 'class-transformer';
import {
  IsByteLength,
  IsEmail,
  IsIn,
  IsString,
  Length,
  MaxLength,
  MinLength,
  ValidateIf,
} from 'class-validator';
import { AVATARS } from '../catalog/catalog.js';
import { Trim } from '../common/transform.js';

/** `@IsOptional` ikut meloloskan null, jadi dipakai ini. */
const Optional = () => ValidateIf((_, value) => value !== undefined);

const Email = () =>
  Transform(({ value }) =>
    typeof value === 'string' ? value.trim().toLowerCase() : value,
  );

// Password sengaja tidak dipangkas: spasi boleh menjadi bagian password.

export class RegisterDto {
  @Trim()
  @Length(1, 50, { message: 'Nama harus 1–50 karakter.' })
  name: string;

  @Email()
  @MaxLength(254, { message: 'Email terlalu panjang.' })
  @IsEmail({}, { message: 'Email tidak valid.' })
  email: string;

  @IsByteLength(0, 72, { message: 'Password terlalu panjang.' })
  @MinLength(8, { message: 'Password minimal 8 karakter.' })
  password: string;
}

export class LoginDto {
  @Email()
  @MaxLength(254, { message: 'Email terlalu panjang.' })
  @IsEmail({}, { message: 'Email tidak valid.' })
  email: string;

  @IsByteLength(1, 72, { message: 'Password wajib diisi.' })
  password: string;
}

export class UpdateMeDto {
  @Trim()
  @Optional()
  @Length(1, 50, { message: 'Nama harus 1–50 karakter.' })
  name?: string;

  @Optional()
  @IsIn(AVATARS, { message: 'Avatar tidak dikenal.' })
  avatarKey?: string;
}

export class ChangePasswordDto {
  @IsString({ message: 'Password lama wajib diisi.' })
  @IsByteLength(1, 72, { message: 'Password lama wajib diisi.' })
  oldPassword: string;

  @IsByteLength(0, 72, { message: 'Password terlalu panjang.' })
  @MinLength(8, { message: 'Password minimal 8 karakter.' })
  newPassword: string;
}
