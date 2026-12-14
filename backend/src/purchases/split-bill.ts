export type BillLine = { price: number; ownerUserId: string | null };

const sum = (numbers: Iterable<number>) => [...numbers].reduce((a, b) => a + b, 0);

/** Bagian tiap orang dalam satu struk (B2, B3). Rumusnya ada di ERD, "Menghitung Bagian Tagihan". */
export function splitBill(lines: BillLine[], payerId: string, participantIds: string[]) {
  const shares = new Map<string, number>();
  const add = (userId: string, amount: number) =>
    shares.set(userId, (shares.get(userId) ?? 0) + amount);

  const shared = lines.filter((line) => line.ownerUserId === null);
  if (shared.length > 0) {
    const total = sum(shared.map((line) => line.price));
    const base = Math.floor(total / participantIds.length);
    for (const userId of participantIds) add(userId, base);
    const rest = total - base * participantIds.length;
    if (rest !== 0) add(payerId, rest);
  }
  for (const { price, ownerUserId } of lines) {
    if (ownerUserId !== null && price > 0) add(ownerUserId, price);
  }

  if (sum(shares.values()) !== sum(lines.map((line) => line.price))) {
    throw new Error('Jumlah bagian tidak sama dengan total struk.');
  }
  return shares;
}
