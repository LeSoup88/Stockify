import { HttpException } from '@nestjs/common';

/** Error yang sengaja dikirim ke aplikasi. Daftar `code` ada di API.md. */
export class AppError extends HttpException {
  constructor(
    status: number,
    readonly code: string,
    message: string,
    readonly details?: Record<string, unknown>,
  ) {
    super(message, status);
  }
}
