import type { Request } from 'express';

/**
 * Di Vercel, `x-real-ip` diisi oleh Vercel dan menimpa kiriman klien.
 * Di luar Vercel header apa pun bisa dipalsukan, jadi yang dipakai alamat koneksinya.
 */
export function clientIp(req: Request): string {
  const header = process.env.VERCEL ? req.headers['x-real-ip'] : undefined;
  return (typeof header === 'string' && header) || (req.socket.remoteAddress ?? '');
}
