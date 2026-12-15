import { Transform } from 'class-transformer';
import { IsInt, IsUUID, Length, Max, Min } from 'class-validator';
import { Trim } from '../common/transform.js';

const AMOUNT = { message: 'Isi nominal minimal Rp1.' };

/**
 * Pengajuan dikirim sebagai multipart (API.md), jadi angkanya datang sebagai teks.
 * Hanya angka bulat polos yang diubah; sisanya ditolak `@IsInt`.
 */
const Amount = () =>
  Transform(({ value }) => (typeof value === 'string' && /^\d{1,10}$/.test(value) ? Number(value) : value));

export class CreateSettlementDto {
  @IsUUID(undefined, { message: 'ID pelunasan tidak valid.' })
  id: string;

  @IsUUID(undefined, { message: 'Penerima tidak dikenal.' })
  toUserId: string;

  @Amount()
  @IsInt(AMOUNT)
  @Min(1, AMOUNT)
  @Max(1_000_000_000, AMOUNT)
  amount: number;
}

export class CashSettlementDto {
  @IsUUID(undefined, { message: 'ID pelunasan tidak valid.' })
  id: string;

  @IsUUID(undefined, { message: 'Pembayar tidak dikenal.' })
  fromUserId: string;

  @IsInt(AMOUNT)
  @Min(1, AMOUNT)
  @Max(1_000_000_000, AMOUNT)
  amount: number;
}

export class RejectSettlementDto {
  @Trim()
  @Length(1, 200, { message: 'Alasan penolakan harus 1–200 karakter.' })
  reason: string;
}
