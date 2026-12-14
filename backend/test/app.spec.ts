import { Body, Controller, Get, INestApplication, Post } from '@nestjs/common';
import { Test } from '@nestjs/testing';
import { Type } from 'class-transformer';
import { IsInt, IsString, ValidateNested } from 'class-validator';
import request from 'supertest';
import { AppModule } from '../src/app.module.js';
import { setupApp } from '../src/app.setup.js';
import { AppError } from '../src/common/app-error.js';
import { Public } from '../src/common/auth.guard.js';
import { PrismaService } from '../src/prisma/prisma.service.js';

class LineDto {
  @IsInt({ message: 'Harga harus angka.' })
  price: number;
}

class BodyDto {
  @IsString({ message: 'Nama wajib diisi.' })
  name: string;

  @ValidateNested({ each: true })
  @Type(() => LineDto)
  lines: LineDto[];
}

@Public()
@Controller('test')
class TestController {
  @Post()
  create(@Body() body: BodyDto) {
    return body;
  }

  @Get('app-error')
  appError() {
    throw new AppError(409, 'OUT_OF_STOCK', 'Stok habis.', { left: 0 });
  }

  @Get('crash')
  crash() {
    throw new Error('rahasia internal');
  }
}

describe('dasar API', () => {
  let app: INestApplication;
  const http = () => request(app.getHttpServer());

  beforeAll(async () => {
    const module = await Test.createTestingModule({
      imports: [AppModule],
      controllers: [TestController],
    }).compile();
    app = setupApp(module.createNestApplication({ logger: false }));
    await app.init();
  });

  afterAll(() => app.close());

  it('GET /health menjawab ok saat database siap', async () => {
    const res = await http().get('/api/v1/health').expect(200);
    expect(res.body).toEqual({ status: 'ok' });
  });

  it('GET /health menjawab error saat database mati', async () => {
    const spy = vi
      .spyOn(app.get(PrismaService), '$queryRaw')
      .mockRejectedValueOnce(new Error('tidak tersambung'));
    const res = await http().get('/api/v1/health').expect(500);
    expect(res.body.code).toBe('INTERNAL_ERROR');
    spy.mockRestore();
  });

  it('menerima body yang valid', async () => {
    const body = { name: 'Galon', lines: [{ price: 1 }] };
    const res = await http().post('/api/v1/test').send(body).expect(201);
    expect(res.body).toEqual(body);
  });

  it('menyebutkan pesan tiap field yang salah, termasuk yang tidak dikenal', async () => {
    const res = await http()
      .post('/api/v1/test')
      .send({ lines: [{ price: 'x' }], hacker: true })
      .expect(400);
    expect(res.body).toEqual({
      code: 'VALIDATION_ERROR',
      message: 'Periksa lagi isianmu.',
      details: {
        name: 'Nama wajib diisi.',
        'lines.0.price': 'Harga harus angka.',
        hacker: 'Field tidak dikenal.',
      },
    });
  });

  it('JSON rusak menjadi VALIDATION_ERROR', async () => {
    const res = await http()
      .post('/api/v1/test')
      .type('json')
      .send('{rusak')
      .expect(400);
    expect(res.body.code).toBe('VALIDATION_ERROR');
  });

  it('body terlalu besar tidak menjadi error server', async () => {
    const res = await http()
      .post('/api/v1/test')
      .send({ name: 'x'.repeat(200_000) })
      .expect(413);
    expect(res.body.code).toBe('VALIDATION_ERROR');
  });

  it('AppError dikirim apa adanya', async () => {
    const res = await http().get('/api/v1/test/app-error').expect(409);
    expect(res.body).toEqual({
      code: 'OUT_OF_STOCK',
      message: 'Stok habis.',
      details: { left: 0 },
    });
  });

  it('error tak terduga tidak membocorkan detail teknis', async () => {
    const res = await http().get('/api/v1/test/crash').expect(500);
    expect(res.body.code).toBe('INTERNAL_ERROR');
    expect(JSON.stringify(res.body)).not.toContain('rahasia');
  });

  it('alamat yang tidak ada', async () => {
    const res = await http().get('/api/v1/tidak-ada').expect(404);
    expect(res.body.code).toBe('NOT_FOUND');
  });
});
