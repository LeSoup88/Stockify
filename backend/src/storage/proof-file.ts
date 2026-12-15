import { randomBytes } from 'node:crypto';
import { HttpException, Injectable } from '@nestjs/common';
import type { CallHandler, ExecutionContext } from '@nestjs/common';
import { FileInterceptor } from '@nestjs/platform-express';
import { AppError } from '../common/app-error.js';

export const MAX_PROOF_BYTES = 4 * 1024 * 1024;

export const invalidFile = (message = 'Bukti harus berupa satu gambar JPG, PNG, atau WebP, maksimal 4 MB.') =>
  new AppError(400, 'INVALID_FILE', message);

const starts = (bytes: Buffer, at: number, sign: number[]) => sign.every((b, i) => bytes[at + i] === b);

/** Jenis file dibaca dari isinya, bukan dari nama atau `Content-Type` kiriman. */
export function inspectProof(bytes: Buffer): { contentType: string; ext: string } {
  if (bytes.length === 0 || bytes.length > MAX_PROOF_BYTES) throw invalidFile();
  if (starts(bytes, 0, [0xff, 0xd8, 0xff])) return { contentType: 'image/jpeg', ext: 'jpg' };
  if (starts(bytes, 0, [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a])) return { contentType: 'image/png', ext: 'png' };
  // WebP: "RIFF" + 4 byte ukuran + "WEBP"
  if (starts(bytes, 0, [0x52, 0x49, 0x46, 0x46]) && starts(bytes, 8, [0x57, 0x45, 0x42, 0x50])) {
    return { contentType: 'image/webp', ext: 'webp' };
  }
  throw invalidFile();
}

/** Nama file dibuat server: tidak bisa ditebak dan tidak memakai nama dari pengguna. */
export const newProofPath = (householdId: string, ext: string) =>
  `${householdId}/${randomBytes(16).toString('hex')}.${ext}`;

const Upload = FileInterceptor('proof', { limits: { fileSize: MAX_PROOF_BYTES, files: 1 } });

/** Satu file di bagian `proof`, dibaca di memori. Semua pelanggaran dari multer dijawab `INVALID_FILE`. */
@Injectable()
export class ProofUpload extends Upload {
  override async intercept(context: ExecutionContext, next: CallHandler) {
    try {
      return await super.intercept(context, next);
    } catch (error) {
      if (error instanceof HttpException && !(error instanceof AppError)) throw invalidFile();
      throw error;
    }
  }
}
