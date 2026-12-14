import { Type } from 'class-transformer';
import {
  ArrayMaxSize,
  ArrayMinSize,
  ArrayUnique,
  IsArray,
  IsInt,
  IsRFC3339,
  IsUUID,
  Length,
  Max,
  Min,
  ValidateNested,
} from 'class-validator';
import { Trim } from '../common/transform.js';
import { Optional } from '../common/validation.js';
import { MAX_QUANTITY } from '../items/dto.js';

const PRICE = { message: 'Harga harus Rp0–Rp100.000.000.' };
const QUANTITY = { message: `Isi angka bulat 1–${MAX_QUANTITY}.` };
const LINES = { message: 'Isi 1–50 barang.' };

/** Tepat salah satu dari `itemId` dan `name`. `entryId` hanya untuk menutup entri bebas. */
export class PurchaseLineDto {
  @Optional()
  @IsUUID(undefined, { message: 'Barang tidak dikenal.' })
  itemId?: string;

  @Trim()
  @Optional()
  @Length(1, 60, { message: 'Nama barang harus 1–60 karakter.' })
  name?: string;

  @Optional()
  @IsUUID(undefined, { message: 'Entri tidak dikenal.' })
  entryId?: string;

  @IsInt(PRICE)
  @Min(0, PRICE)
  @Max(100_000_000, PRICE)
  price: number;

  @Optional()
  @IsInt(QUANTITY)
  @Min(1, QUANTITY)
  @Max(MAX_QUANTITY, QUANTITY)
  quantity?: number;
}

export class CreatePurchaseDto {
  @IsUUID(undefined, { message: 'ID pembelian tidak valid.' })
  id: string;

  @IsRFC3339({ message: 'Tanggal tidak valid.' })
  purchasedAt: string;

  @IsUUID(undefined, { message: 'Pilih siapa yang membayar.' })
  payerId: string;

  @IsArray({ message: 'Pilih peserta patungan.' })
  @IsUUID(undefined, { each: true, message: 'Peserta tidak dikenal.' })
  @ArrayUnique({ message: 'Ada peserta yang terpilih dua kali.' })
  participantIds: string[];

  @IsArray(LINES)
  @ArrayMinSize(1, LINES)
  @ArrayMaxSize(50, LINES)
  @ValidateNested({ each: true, message: 'Baris barang tidak valid.' })
  @Type(() => PurchaseLineDto)
  lines: PurchaseLineDto[];
}

export class PurchasePageDto {
  @Optional()
  @Type(() => Number)
  @IsInt({ message: 'Halaman tidak valid.' })
  @Min(1, { message: 'Halaman tidak valid.' })
  @Max(100_000, { message: 'Halaman tidak valid.' })
  page?: number;
}
