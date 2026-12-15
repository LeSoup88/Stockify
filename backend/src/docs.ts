import type { INestApplication } from '@nestjs/common';
import { DocumentBuilder, SwaggerModule, type OpenAPIObject } from '@nestjs/swagger';
import metadata from './metadata.js';

// Swagger UI dimuat dari CDN, bukan dari file statis di server: file statis sering tidak ikut ter-deploy di Vercel.
// Pengguna menempelkan token login di halaman ini, jadi versinya dikunci persis dan diperiksa dengan integrity.
// Mengganti versi berarti menghitung ulang hash: openssl dgst -sha384 -binary <file> | openssl base64 -A
const PAGE = `<!DOCTYPE html>
<html lang="id">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Stockify API</title>
<link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/swagger-ui-dist@5.36.0/swagger-ui.css" integrity="sha384-z/AtSaOHGn5MJ5auAHXUypohywlIWLBZo1jeGmhdpVIbCnFhxAH92cwdV41oyINc" crossorigin="anonymous">
</head>
<body>
<div id="ui"></div>
<script src="https://cdn.jsdelivr.net/npm/swagger-ui-dist@5.36.0/swagger-ui-bundle.js" integrity="sha384-fUpRgC19yPykTqzdrUbdAg8NTiu16NEKf9U12J+IJWCg8/1mEI8f2+PEIz60Wyd+" crossorigin="anonymous"></script>
<script>SwaggerUIBundle({ url: 'docs-json', dom_id: '#ui', persistAuthorization: false });</script>
</body>
</html>`;

/**
 * Halaman dokumentasi API: `GET /api/v1/docs` dan spesifikasinya di `/api/v1/docs-json`.
 * Dipasang di adapter HTTP, jadi tidak lewat guard login. Isinya hanya daftar endpoint dan bentuk request,
 * tanpa data atau rahasia. Spesifikasi dibuat saat pertama diminta, supaya server tidak lebih lambat menyala.
 */
export function setupDocs(app: INestApplication) {
  let document: OpenAPIObject | undefined;
  const http = app.getHttpAdapter();
  http.get('/api/v1/docs', (_req: unknown, res: { type(t: string): { send(b: string): void } }) => res.type('html').send(PAGE));
  http.get('/api/v1/docs-json', async (_req: unknown, res: { json(b: unknown): void }) => {
    // Plugin Swagger hanya jalan di `nest build`; Vercel dan Vitest mengompilasi sendiri, jadi keterangan DTO dimuat dari file buatan skrip.
    // Bila gagal, dokumentasi tetap terbit (tanpa isi skema); server tidak ikut mati.
    if (!document) await SwaggerModule.loadPluginMetadata(metadata).catch((err: unknown) => console.error('Metadata Swagger gagal dimuat', err));
    document ??= withPathParams(SwaggerModule.createDocument(
      app,
      new DocumentBuilder()
        .setTitle('Stockify API')
        .setDescription('Stok rumah tangga, Shopping List bersama, dan patungan. Semua endpoint butuh token dari POST /auth/login kecuali /health, /auth/register, dan /auth/login. Isi token lewat tombol Authorize.')
        .setVersion('1.0')
        .addBearerAuth()
        .build(),
    ));
    res.json({ ...document, security: [{ bearer: [] }] });
  });
}

/** Parameter di alamat (mis. :h) dibaca lewat dekorator buatan sendiri, jadi tidak ikut terdeteksi. Dilengkapi di sini agar "Try it out" punya isiannya. */
function withPathParams(document: OpenAPIObject) {
  for (const [path, operations] of Object.entries(document.paths)) {
    const names = [...path.matchAll(/\{(\w+)\}/g)].map((m) => m[1]);
    for (const operation of Object.values(operations) as { parameters?: { name: string }[] }[]) {
      const known = new Set((operation.parameters ??= []).map((p) => p.name));
      for (const name of names) {
        if (!known.has(name)) operation.parameters.push({ name, in: 'path', required: true, schema: { type: 'string' } } as never);
      }
    }
  }
  return document;
}
