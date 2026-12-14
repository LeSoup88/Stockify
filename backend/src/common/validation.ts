import { ValidationError, ValidationPipe } from '@nestjs/common';
import { ValidateIf } from 'class-validator';
import { AppError } from './app-error.js';

/** Boleh tidak dikirim, tetapi tidak boleh null (`@IsOptional` ikut meloloskan null). */
export const Optional = () => ValidateIf((_, value) => value !== undefined);

export const validationError = (details: Record<string, string>) =>
  new AppError(400, 'VALIDATION_ERROR', 'Periksa lagi isianmu.', details);

/** Contoh hasil: `{ "email": "Email tidak valid.", "lines.0.price": "…" }` */
function messagesByField(
  errors: ValidationError[],
  parent = '',
): Record<string, string> {
  const result: Record<string, string> = {};
  for (const { property, constraints, children } of errors) {
    const path = parent + property;
    if (constraints) {
      result[path] =
        'whitelistValidation' in constraints
          ? 'Field tidak dikenal.'
          : Object.values(constraints)[0];
    }
    Object.assign(result, messagesByField(children ?? [], `${path}.`));
  }
  return result;
}

export function createValidationPipe() {
  return new ValidationPipe({
    whitelist: true,
    forbidNonWhitelisted: true,
    transform: true,
    exceptionFactory: (errors) => validationError(messagesByField(errors)),
  });
}
