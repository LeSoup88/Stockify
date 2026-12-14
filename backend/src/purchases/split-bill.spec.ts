import { splitBill } from './split-bill.js';

const shared = (price: number) => ({ price, ownerUserId: null });
const split = (lines: Parameters<typeof splitBill>[0], payer: string, participants: string[]) =>
  Object.fromEntries(splitBill(lines, payer, participants));

describe('splitBill', () => {
  it('S1: sisa pembagian ditanggung pembayar', () => {
    expect(split([shared(10_000)], 'budi', ['ani', 'budi', 'citra'])).toEqual({ ani: 3333, budi: 3334, citra: 3333 });
  });

  it('S2: pembayar yang bukan peserta tidak punya baris jika habis dibagi', () => {
    expect(split([shared(10_000)], 'budi', ['ani', 'citra'])).toEqual({ ani: 5000, citra: 5000 });
  });

  it('S3: pembayar yang bukan peserta tetap menanggung sisanya', () => {
    expect(split([shared(10_001)], 'budi', ['ani', 'citra'])).toEqual({ ani: 5000, citra: 5000, budi: 1 });
  });

  it('S4: baris bersama dijumlah dulu, bukan dibulatkan per baris', () => {
    expect(split([shared(5000), shared(5000)], 'ani', ['ani', 'budi', 'citra'])).toEqual({ ani: 3334, budi: 3333, citra: 3333 });
  });

  it('S5: barang pribadi dibebankan penuh ke pemiliknya', () => {
    expect(split([shared(20_000), { price: 25_000, ownerUserId: 'ani' }], 'budi', ['ani', 'budi'])).toEqual({ ani: 35_000, budi: 10_000 });
  });

  it('S6: hanya barang pribadi, tanpa peserta', () => {
    expect(split([{ price: 25_000, ownerUserId: 'ani' }], 'ani', [])).toEqual({ ani: 25_000 });
  });

  it('S7 dan S8: peserta yang bagiannya Rp0 tetap tercatat', () => {
    expect(split([shared(1)], 'ani', ['ani', 'budi', 'citra'])).toEqual({ ani: 1, budi: 0, citra: 0 });
    expect(split([shared(0)], 'ani', ['ani', 'budi'])).toEqual({ ani: 0, budi: 0 });
    expect(split([{ price: 0, ownerUserId: 'ani' }], 'budi', [])).toEqual({});
  });

  it('S9: kombinasi acak selalu berjumlah sama dengan total struk', () => {
    const random = (max: number) => Math.floor(Math.random() * max);
    const people = Array.from({ length: 20 }, (_, i) => `orang-${i}`);
    for (let i = 0; i < 2000; i++) {
      const participants = people.filter(() => random(2));
      const lines = Array.from({ length: 1 + random(50) }, () => ({
        price: random(20_000_001),
        ownerUserId: participants.length === 0 || random(3) === 0 ? people[random(20)] : null,
      }));
      const shares = [...splitBill(lines, people[random(20)], participants).values()];
      expect(shares.every((amount) => Number.isInteger(amount) && amount >= 0)).toBe(true);
      expect(shares.reduce((a, b) => a + b, 0)).toBe(lines.reduce((sum, { price }) => sum + price, 0));
    }
  });

  it('menolak baris bersama tanpa peserta', () => {
    expect(() => split([shared(1000)], 'ani', [])).toThrow();
  });
});
