import { Injectable, Logger } from '@nestjs/common';
import { AppError } from '../common/app-error.js';

const BUCKET = 'proofs';
const TIMEOUT_MS = 8_000;

const unavailable = () =>
  new AppError(503, 'STORAGE_UNAVAILABLE', 'Penyimpanan bukti sedang bermasalah. Coba lagi sebentar lagi.');

/** Pesan buatan kita sendiri (status HTTP), aman dicatat. Pesan error dari `fetch` bisa memuat isi header, termasuk kunci. */
class StorageFailure extends Error {}

const safe = (error: unknown) => (error instanceof StorageFailure ? error.message : error instanceof Error ? error.name : 'tidak diketahui');

/**
 * Supabase Storage lewat REST bawaan (`fetch`, tanpa library). Kunci `sb_secret_…` bukan JWT:
 * dikirim lewat header `apikey`, bukan `Authorization: Bearer`. Kunci tidak pernah masuk log atau pesan error.
 * Env kosong atau Storage gagal tidak mematikan fitur lain; hanya yang butuh file yang gagal.
 */
@Injectable()
export class StorageService {
  private readonly logger = new Logger(StorageService.name);

  private settings() {
    const url = process.env.SUPABASE_URL?.trim().replace(/\/+$/, '');
    const key = process.env.SUPABASE_SECRET_KEY?.trim();
    return url && key ? { base: `${url}/storage/v1`, key } : null;
  }

  private async call(path: string, init: { method: string; headers?: Record<string, string>; body?: BodyInit }) {
    const settings = this.settings();
    if (!settings) throw new StorageFailure('Storage belum dikonfigurasi.');
    return fetch(`${settings.base}${path}`, {
      ...init,
      headers: { apikey: settings.key, ...init.headers },
      signal: AbortSignal.timeout(TIMEOUT_MS),
    });
  }

  /** Hanya nama kelas error dan status yang dicatat. */
  private fail(action: string, error: unknown): never {
    this.logger.error(`${action} gagal: ${safe(error)}`);
    throw unavailable();
  }

  /** `upsert` mati, jadi tidak pernah menimpa file lain. */
  async upload(path: string, bytes: Buffer, contentType: string) {
    try {
      const res = await this.call(`/object/${BUCKET}/${path}`, {
        method: 'POST',
        headers: { 'Content-Type': contentType, 'x-upsert': 'false' },
        body: new Uint8Array(bytes),
      });
      if (!res.ok) throw new StorageFailure(`status ${res.status}`);
    } catch (error) {
      this.fail('Unggah bukti', error);
    }
  }

  /** Tidak pernah melempar: file yang tertinggal di bucket private tidak boleh menggagalkan aksi pengguna (ERD). */
  async remove(paths: string[]) {
    if (paths.length === 0 || !this.settings()) return;
    try {
      const res = await this.call(`/object/${BUCKET}`, {
        method: 'DELETE',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ prefixes: paths }),
      });
      if (!res.ok) throw new StorageFailure(`status ${res.status}`);
    } catch (error) {
      this.logger.warn(`Hapus ${paths.length} file bukti gagal: ${safe(error)}`);
    }
  }

  /** URL bertanda tangan yang berlaku 5 menit. */
  async signedUrl(path: string) {
    try {
      const res = await this.call(`/object/sign/${BUCKET}/${path}`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ expiresIn: 300 }),
      });
      if (!res.ok) throw new StorageFailure(`status ${res.status}`);
      const { signedURL } = (await res.json()) as { signedURL?: string };
      if (!signedURL) throw new StorageFailure('jawaban tanpa signedURL');
      const settings = this.settings()!;
      return signedURL.startsWith('http') ? signedURL : `${settings.base}${signedURL.replace(/^\/storage\/v1/, '')}`;
    } catch (error) {
      this.fail('Membuat URL bukti', error);
    }
  }
}
