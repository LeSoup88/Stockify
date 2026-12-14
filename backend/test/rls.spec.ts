import { PrismaService } from '../src/prisma/prisma.service.js';

describe('RLS', () => {
  let db: PrismaService;
  beforeAll(() => {
    db = new PrismaService();
  });
  afterAll(() => db.$disconnect());

  it('aktif di semua tabel, termasuk _prisma_migrations', async () => {
    const off = await db.$queryRaw<{ relname: string }[]>`
      SELECT relname FROM pg_class
      WHERE relnamespace = 'public'::regnamespace AND relkind = 'r' AND NOT relrowsecurity`;
    expect(off).toEqual([]);
  });

  it('server adalah pemilik tabel tanpa hak superuser', async () => {
    const [role] = await db.$queryRaw<{ rolsuper: boolean; rolbypassrls: boolean }[]>`
      SELECT rolsuper, rolbypassrls FROM pg_roles WHERE rolname = current_user`;
    expect(role).toEqual({ rolsuper: false, rolbypassrls: false });
  });

  it('peran lain tidak bisa membaca atau menulis walaupun diberi hak tabel', async () => {
    await db.$executeRawUnsafe('GRANT SELECT, INSERT ON ALL TABLES IN SCHEMA public TO tamu');
    const asGuest = <T>(sql: string) =>
      db.$transaction(async (tx) => {
        await tx.$executeRawUnsafe('SET LOCAL ROLE tamu');
        return tx.$queryRawUnsafe<T>(sql);
      });
    // Kategori selalu terisi oleh seed.
    expect(await db.category.count()).toBe(6);
    expect(await asGuest('SELECT * FROM categories')).toEqual([]);
    await expect(
      asGuest("INSERT INTO categories (id, name) VALUES (99, 'x') RETURNING id"),
    ).rejects.toThrow(/row-level security|42501/);
  });
});
