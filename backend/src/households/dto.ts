import { Transform } from 'class-transformer';
import { IsUUID, Length, Matches } from 'class-validator';
import { Trim } from '../common/transform.js';

/** Tanpa karakter yang mirip: 0, O, 1, I. */
export const INVITE_ALPHABET = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';

export class HouseholdNameDto {
  @Trim()
  @Length(1, 50, { message: 'Nama household harus 1–50 karakter.' })
  name: string;
}

export class TransferOwnerDto {
  @IsUUID(undefined, { message: 'Pilih anggota yang menjadi owner.' })
  userId: string;
}

export class JoinDto {
  @Transform(({ value }) =>
    typeof value === 'string' ? value.trim().toUpperCase() : value,
  )
  @Matches(new RegExp(`^[${INVITE_ALPHABET}]{6}$`), {
    message: 'Kode undangan terdiri dari 6 huruf atau angka.',
  })
  inviteCode: string;
}
