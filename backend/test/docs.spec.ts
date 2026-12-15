import type { INestApplication } from '@nestjs/common';
import { http, startApp } from './helpers.js';

describe('dokumentasi API (Swagger)', () => {
  let app: INestApplication;
  beforeAll(async () => {
    app = await startApp();
  });
  afterAll(() => app.close());

  it('halaman dan spesifikasinya terbuka tanpa login, tanpa rahasia', async () => {
    const page = await http(app).get('/api/v1/docs').expect(200);
    expect(page.text).toContain('SwaggerUIBundle');
    // Skrip dan gaya dari luar harus berversi persis dan berintegrity.
    const tags = page.text.match(/<(?:script|link)[^>]*https:\/\/[^>]*>/g) ?? [];
    expect(tags.length).toBe(2);
    for (const tag of tags) {
      expect(tag).toMatch(/@\d+\.\d+\.\d+\//);
      expect(tag).toMatch(/integrity="sha384-[A-Za-z0-9+/=]+"/);
      expect(tag).toContain('crossorigin="anonymous"');
    }
    const spec = await http(app).get('/api/v1/docs-json').expect(200);
    expect(Object.keys(spec.body.paths)).toContain('/api/v1/auth/login');
    expect(Object.keys(spec.body.paths).length).toBeGreaterThan(25);
    expect(spec.body.security).toEqual([{ bearer: [] }]);
    // Parameter :h dilengkapi walau dibaca lewat dekorator buatan sendiri.
    const items = spec.body.paths['/api/v1/households/{h}/items'].get;
    expect(items.parameters.map((p: { name: string }) => p.name)).toContain('h');
    const text = JSON.stringify(spec.body);
    for (const secret of [process.env.JWT_SECRET, process.env.DATABASE_URL, 'sb_secret']) expect(text).not.toContain(secret!);
  });

  it('endpoint lain tetap butuh login', async () => {
    await http(app).get('/api/v1/me').expect(401);
    await http(app).get('/api/v1/households/x/items').expect(401);
  });
});
