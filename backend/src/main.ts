import { existsSync } from 'node:fs';
import { NestFactory } from '@nestjs/core';
import { AppModule } from './app.module.js';
import { setupApp } from './app.setup.js';

// Di Render variabelnya diisi lewat dashboard, jadi file .env tidak ada.
if (existsSync('.env')) process.loadEnvFile();

const app = setupApp(await NestFactory.create(AppModule));
await app.listen(process.env.PORT ?? 3000);
