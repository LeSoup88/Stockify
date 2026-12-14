import { IsBoolean, IsIn, IsInt, IsOptional, Length, Max, Min } from 'class-validator';
import { CATEGORY_IDS, ICONS, UNITS } from '../catalog/catalog.js';
import { Trim } from '../common/transform.js';
import { Optional } from '../common/validation.js';
import { ItemStatus } from '../generated/prisma/client.js';

export const MAX_QUANTITY = 9999;

const IsStatus = () =>
  IsIn(Object.values(ItemStatus), { message: 'Status tidak dikenal.' });

const IsStock = () => (target: object, key: string) => {
  const message = `Isi angka bulat 0–${MAX_QUANTITY}.`;
  IsInt({ message })(target, key);
  Min(0, { message })(target, key);
  Max(MAX_QUANTITY, { message })(target, key);
};

/** Jumlah, satuan, dan batas: ketiganya null atau tidak dikirim = tidak dilacak. */
class TrackingDto {
  @IsOptional()
  @IsStock()
  quantity?: number | null;

  @IsOptional()
  @IsIn(UNITS, { message: 'Satuan tidak dikenal.' })
  unit?: string | null;

  @IsOptional()
  @IsStock()
  lowThreshold?: number | null;

  @Optional()
  @IsStatus()
  status?: ItemStatus;
}

export class StatusDto {
  @IsStatus()
  status: ItemStatus;
}

export class QuantityDto {
  @IsStock()
  quantity: number;
}

export class CreateItemDto extends TrackingDto {
  @Trim()
  @Length(1, 60, { message: 'Nama barang harus 1–60 karakter.' })
  name: string;

  @IsIn(CATEGORY_IDS, { message: 'Kategori tidak dikenal.' })
  categoryId: number;

  @IsIn(ICONS, { message: 'Ikon tidak dikenal.' })
  iconKey: string;

  @IsBoolean({ message: 'Pilih bersama atau pribadi.' })
  isPersonal: boolean;
}

export class UpdateItemDto extends TrackingDto {
  @Trim()
  @Optional()
  @Length(1, 60, { message: 'Nama barang harus 1–60 karakter.' })
  name?: string;

  @Optional()
  @IsIn(CATEGORY_IDS, { message: 'Kategori tidak dikenal.' })
  categoryId?: number;

  @Optional()
  @IsIn(ICONS, { message: 'Ikon tidak dikenal.' })
  iconKey?: string;

  @Optional()
  @IsBoolean({ message: 'Pilih bersama atau pribadi.' })
  isPersonal?: boolean;
}
