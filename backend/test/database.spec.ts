import { randomUUID } from 'node:crypto';
import { PrismaService } from '../src/prisma/prisma.service.js';

describe('constraint ERD', () => {
  let db: PrismaService;
  let kos: string;
  let lain: string;
  let ani: string;
  let budi: string;

  const run = (sql: string) => db.$executeRawUnsafe(sql);
  const count = async (table: string, where: string) => {
    const [row] = await db.$queryRawUnsafe<{ n: number }[]>(
      `SELECT count(*)::int AS n FROM ${table} WHERE ${where}`,
    );
    return row.n;
  };
  const UNIQUE = '23505';
  const CHECK = '23514';
  const FOREIGN_KEY = /23503|23001/;

  const user = (email: string) =>
    db.user.create({
      data: { name: 'Uji', email, passwordHash: 'x', avatarKey: 'cat' },
    });
  const household = () =>
    db.household.create({
      data: { name: 'Uji', inviteCode: randomUUID().slice(0, 6) },
    });
  const member = (
    householdId: string,
    userId: string,
    role: 'owner' | 'member' = 'member',
    leftAt: Date | null = null,
  ) =>
    run(`INSERT INTO household_members (household_id, user_id, role, left_at)
      VALUES ('${householdId}', '${userId}', '${role}', ${leftAt ? 'now()' : 'NULL'})`);
  /** `tracked` = "quantity, unit, low_threshold" dalam SQL. */
  const item = (
    name: string,
    status = 'aman',
    tracked = 'NULL, NULL, NULL',
    owner?: string,
    householdId = kos,
  ) =>
    run(`INSERT INTO items (household_id, category_id, owner_user_id, created_by,
        name, icon_key, status, quantity, unit, low_threshold)
      VALUES ('${householdId}', 1, ${owner ? `'${owner}'` : 'NULL'}, '${ani}',
        '${name}', 'egg', '${status}', ${tracked})`);
  const itemId = async (name: string) =>
    (await db.item.findFirstOrThrow({ where: { name, householdId: kos } })).id;
  const entry = (item: string | null, name: string | null) =>
    run(`INSERT INTO shopping_list_entries (household_id, item_id, name, created_by)
      VALUES ('${kos}', ${item ? `'${item}'` : 'NULL'}, ${name ? `'${name}'` : 'NULL'}, '${ani}')`);
  const purchase = async (householdId = kos) =>
    (
      await db.purchase.create({
        data: {
          id: randomUUID(),
          householdId,
          payerId: ani,
          createdBy: ani,
          purchasedAt: new Date(),
        },
      })
    ).id;
  const line = (purchaseId: string, price: number, tracked = 'NULL, NULL') =>
    run(`INSERT INTO purchase_items (purchase_id, name, price, quantity, unit)
      VALUES ('${purchaseId}', 'Telur', ${price}, ${tracked})`);
  const settlement = (
    from: string,
    to: string,
    amount = 1000,
    status = 'pending',
  ) =>
    run(`INSERT INTO settlements (id, household_id, from_user_id, to_user_id, amount, status, created_by)
      VALUES (gen_random_uuid(), '${kos}', '${from}', '${to}', ${amount}, '${status}', '${from}')`);

  beforeAll(async () => {
    db = new PrismaService();
    ani = (await user('ani@contoh.test')).id;
    budi = (await user('budi@contoh.test')).id;
    kos = (await household()).id;
    lain = (await household()).id;
  });

  afterAll(() => db.$disconnect());

  it('seed mengisi 6 kategori dan aman diulang', async () => {
    const categories = await db.category.findMany({ orderBy: { id: 'asc' } });
    expect(categories.map((c) => c.name)).toEqual([
      'Air & Gas',
      'Listrik',
      'Mandi',
      'Dapur',
      'Kebersihan',
      'Lainnya',
    ]);
  });

  it('email harus huruf kecil dan unik', async () => {
    const insert = (email: string) =>
      run(`INSERT INTO users (name, email, password_hash, avatar_key)
        VALUES ('Uji', '${email}', 'x', 'cat')`);
    await expect(insert('Ani@contoh.test')).rejects.toThrow(CHECK);
    await expect(insert('ani@contoh.test')).rejects.toThrow(UNIQUE);
  });

  it('satu household aktif per orang dan satu owner aktif per household', async () => {
    await member(kos, ani, 'owner');
    await expect(member(lain, ani)).rejects.toThrow(UNIQUE);
    await expect(member(kos, budi, 'owner')).rejects.toThrow(UNIQUE);
    await member(kos, budi, 'owner', new Date());
    await member(kos, budi, 'member', new Date());
    await member(lain, budi);
  });

  it('nama barang unik tanpa membedakan huruf besar, terpisah untuk bersama dan pribadi', async () => {
    await item('Sampo');
    await expect(item('SAMPO')).rejects.toThrow(UNIQUE);
    await item('sampo', 'aman', undefined, ani);
    await expect(item('Sampo', 'aman', undefined, ani)).rejects.toThrow(UNIQUE);
    await item('Sampo', 'aman', undefined, budi);
    await item('Sampo', 'aman', undefined, undefined, lain);
  });

  it('jumlah, satuan, dan batas minimum terisi semua atau kosong semua', async () => {
    await expect(item('A1', 'aman', "5, 'butir', NULL")).rejects.toThrow(CHECK);
    await expect(item('A1', 'aman', 'NULL, NULL, 2')).rejects.toThrow(CHECK);
    await expect(item('A1', 'habis', "-1, 'butir', 2")).rejects.toThrow(CHECK);
    await expect(item('A1', 'aman', "5, 'butir', -1")).rejects.toThrow(CHECK);
  });

  it('status barang yang dilacak harus cocok dengan jumlahnya (B13)', async () => {
    const statuses = ['aman', 'hampir_habis', 'habis'];
    const cases = [
      [0, 2, 'habis'],
      [0, 0, 'habis'],
      [1, 2, 'hampir_habis'],
      [2, 2, 'hampir_habis'],
      [3, 2, 'aman'],
      [1, 0, 'aman'],
    ] as const;
    for (const [quantity, threshold, correct] of cases) {
      for (const status of statuses) {
        const insert = item(
          `S${quantity}-${threshold}`,
          status,
          `${quantity}, 'butir', ${threshold}`,
        );
        if (status === correct) await insert;
        else await expect(insert).rejects.toThrow(CHECK);
      }
    }
    for (const status of statuses) await item(`Bebas ${status}`, status);
  });

  it('entri belanja: satu per barang, dan berisi barang atau nama saja', async () => {
    await item('Galon');
    const galon = await itemId('Galon');
    await entry(galon, null);
    await expect(entry(galon, null)).rejects.toThrow(UNIQUE);
    await expect(entry(galon, 'Galon')).rejects.toThrow(CHECK);
    await expect(entry(null, null)).rejects.toThrow(CHECK);
    await entry(null, 'Lampu');
    await entry(null, 'Lampu');
  });

  it('baris pembelian dan bagian tagihan', async () => {
    const id = await purchase();
    await line(id, 0);
    await line(id, 28000, "10, 'butir'");
    await expect(line(id, -1)).rejects.toThrow(CHECK);
    await expect(line(id, 1, "0, 'butir'")).rejects.toThrow(CHECK);
    await expect(line(id, 1, '1, NULL')).rejects.toThrow(CHECK);
    await expect(line(id, 1, "NULL, 'butir'")).rejects.toThrow(CHECK);

    const share = (userId: string, amount: number) =>
      run(`INSERT INTO purchase_shares VALUES ('${id}', '${userId}', ${amount})`);
    await share(ani, 0);
    await expect(share(ani, 1)).rejects.toThrow(UNIQUE);
    await expect(share(budi, -1)).rejects.toThrow(CHECK);
  });

  it('pelunasan: nominal positif, dua orang berbeda, satu pending per arah (B12)', async () => {
    await expect(settlement(ani, budi, 0)).rejects.toThrow(CHECK);
    await expect(settlement(ani, ani)).rejects.toThrow(CHECK);
    await settlement(ani, budi);
    await expect(settlement(ani, budi)).rejects.toThrow(UNIQUE);
    await settlement(budi, ani);
    await settlement(ani, budi, 1000, 'confirmed');
    await settlement(ani, budi, 1000, 'rejected');
  });

  it('menghapus barang menghapus log dan entrinya, tetapi riwayat pembelian tetap ada', async () => {
    await item('Tisu');
    const tisu = await itemId('Tisu');
    await entry(tisu, null);
    await db.itemStatusLog.create({
      data: {
        itemId: tisu,
        userId: ani,
        fromStatus: 'aman',
        toStatus: 'habis',
      },
    });
    const id = await purchase();
    await db.purchaseItem.create({
      data: { purchaseId: id, itemId: tisu, name: 'Tisu', price: 5000 },
    });

    await db.item.delete({ where: { id: tisu } });
    expect(await count('item_status_logs', `item_id = '${tisu}'`)).toBe(0);
    expect(await count('shopping_list_entries', `item_id = '${tisu}'`)).toBe(0);
    expect(
      await db.purchaseItem.findMany({ where: { purchaseId: id } }),
    ).toMatchObject([{ name: 'Tisu', price: 5000, itemId: null }]);
  });

  it('pengguna yang punya data tidak bisa dihapus', async () => {
    await expect(run(`DELETE FROM users WHERE id = '${ani}'`)).rejects.toThrow(
      FOREIGN_KEY,
    );
  });

  it('menghapus household menghapus semua isinya', async () => {
    // Tes lain memakai database yang sama, jadi hanya baris milik household ini yang dihitung.
    const purchases = await db.purchase.findMany({ where: { householdId: kos } });
    const ofKos = `purchase_id IN (${purchases.map(({ id }) => `'${id}'`).join()})`;
    expect(await count('purchase_items', ofKos)).toBeGreaterThan(0);
    expect(await count('purchase_shares', ofKos)).toBeGreaterThan(0);
    await db.household.delete({ where: { id: kos } });
    for (const table of [
      'household_members',
      'items',
      'shopping_list_entries',
      'purchases',
      'settlements',
    ]) {
      expect(await count(table, `household_id = '${kos}'`)).toBe(0);
    }
    expect(await count('purchase_items', ofKos)).toBe(0);
    expect(await count('purchase_shares', ofKos)).toBe(0);
    expect(await count('household_members', `household_id = '${lain}'`)).toBe(1);
  });
});
