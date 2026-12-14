import { ArgumentsHost, Catch, ExceptionFilter, Logger } from '@nestjs/common';
import type { Response } from 'express';
import { AppError } from './app-error.js';

@Catch()
export class ErrorFilter implements ExceptionFilter {
  private readonly logger = new Logger(ErrorFilter.name);

  catch(exception: unknown, host: ArgumentsHost) {
    const error = this.toAppError(exception);
    host
      .switchToHttp()
      .getResponse<Response>()
      .status(error.getStatus())
      .json({
        code: error.code,
        message: error.message,
        details: error.details,
      });
  }

  private toAppError(exception: unknown): AppError {
    if (exception instanceof AppError) return exception;

    // HttpException bawaan Nest dan error body-parser sama-sama punya `status`.
    const status = (exception as { status?: unknown } | null)?.status;
    if (status === 404) {
      return new AppError(404, 'NOT_FOUND', 'Alamat tidak ditemukan.');
    }
    if (typeof status === 'number' && status >= 400 && status < 500) {
      return new AppError(
        status,
        'VALIDATION_ERROR',
        'Permintaan tidak bisa dibaca.',
      );
    }

    this.logger.error(
      exception instanceof Error ? exception.stack : String(exception),
    );
    return new AppError(
      500,
      'INTERNAL_ERROR',
      'Terjadi kesalahan di server. Coba lagi nanti.',
    );
  }
}
