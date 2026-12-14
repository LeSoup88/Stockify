import { IsUUID, Length } from 'class-validator';
import { Trim } from '../common/transform.js';
import { Optional } from '../common/validation.js';

/** Tepat salah satu: barang, atau nama entri bebas. */
export class CreateEntryDto {
  @Optional()
  @IsUUID(undefined, { message: 'Barang tidak dikenal.' })
  itemId?: string;

  @Trim()
  @Optional()
  @Length(1, 60, { message: 'Nama harus 1–60 karakter.' })
  name?: string;
}
