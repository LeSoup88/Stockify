import { existsSync } from 'node:fs';
import { NestFactory } from '@nestjs/core';
import { AppModule } from './app.module.js';
import { setupApp } from './app.setup.js';

async function bootstrap() {
  // Di Vercel variabelnya diisi lewat dashboard, jadi file .env tidak ada.
  if (existsSync('.env')) process.loadEnvFile();

  const app = setupApp(await NestFactory.create(AppModule));
  await app.listen(process.env.PORT ?? 3000);
}
// Jangan di-await: Vercel mencegat listen() sehingga await tidak pernah selesai dan server macet.
void bootstrap();
