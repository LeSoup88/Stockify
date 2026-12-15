import type { INestApplication } from '@nestjs/common';
import { ErrorFilter } from './common/error.filter.js';
import { createValidationPipe } from './common/validation.js';
import { setupDocs } from './docs.js';

/** Dipakai main.ts dan tes, supaya keduanya berperilaku sama. */
export function setupApp(app: INestApplication) {
  app.setGlobalPrefix('api/v1');
  app.useGlobalPipes(createValidationPipe());
  app.useGlobalFilters(new ErrorFilter());
  setupDocs(app);
  app.enableShutdownHooks();
  return app;
}
