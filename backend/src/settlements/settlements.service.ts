import { Injectable } from '@nestjs/common';
import { isUUID } from 'class-validator';
import { balancesOf } from '../balances/open-balances.js';
import { AppError } from '../common/app-error.js';
import { inHousehold } from '../common/household-lock.js';
import { isUniqueViolation } from '../common/prisma-errors.js';
import type { HouseholdMember, Prisma, Settlement } from '../generated/prisma/client.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { inspectProof, newProofPath } from '../storage/proof-file.js';
import { StorageService } from '../storage/storage.service.js';
import type { CashSettlementDto, CreateSettlementDto } from './dto.js';

const notFound = () => new AppError(404, 'SETTLEMENT_NOT_FOUND', 'Pelunasan tidak ditemukan.');
const notPending = () =>
  new AppError(409, 'SETTLEMENT_NOT_PENDING', 'Pengajuan ini sudah ditanggapi atau dibatalkan.');
const duplicateId = () =>
  new AppError(409, 'DUPLICATE_ID', 'Pelunasan ini tidak bisa disimpan. Ulangi dari awal.');
const pendingExists = () =>
  new AppError(409, 'PENDING_SETTLEMENT_EXISTS', 'Masih ada pengajuan yang menunggu. Tanggapi atau batalkan dulu.');

const rupiah = (amount: number) => `Rp${amount.toLocaleString('id-ID')}`;

export const settlementView = (s: Settlement) => ({
  id: s.id,
  fromUserId: s.fromUserId,
  toUserId: s.toUserId,
  amount: s.amount,
  status: s.status,
  createdAt: s.createdAt,
  respondedAt: s.respondedAt,
  rejectReason: s.rejectReason,
  // Hanya penanda: nama file di Storage tidak pernah keluar dari server.
  hasProof: s.proofPath !== null,
});

type NewSettlement = { id: string; fromUserId: string; toUserId: string; amount: number };

@Injectable()
export class SettlementsService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly storage: StorageService,
  ) {}

  /**
   * Pemeriksaan yang boleh dijalankan dengan atau tanpa kunci household. Mengembalikan catatan yang
   * sudah ada (kiriman ulang) atau null jika boleh disimpan; selain itu menolak.
   */
  private async precheck(
    db: Prisma.TransactionClient,
    { householdId, userId }: HouseholdMember,
    { id, fromUserId, toUserId, amount }: NewSettlement,
  ) {
    // Diperiksa paling awal: kiriman ulang tetap berhasil walaupun saldonya sudah berubah.
    const existing = await db.settlement.findUnique({ where: { id } });
    if (existing) {
      if (existing.householdId !== householdId || existing.createdBy !== userId) throw duplicateId();
      return existing;
    }

    // B12: satu pengajuan menunggu per arah. Untuk catat penerimaan, pengajuannya ditanggapi dulu.
    const pending = await db.settlement.count({
      where: { householdId, fromUserId, toUserId, status: 'pending' },
    });
    if (pending > 0) throw pendingExists();

    const debt = -((await balancesOf(db, householdId, fromUserId)).get(toUserId) ?? 0);
    if (amount > debt) {
      const max = Math.max(debt, 0);
      throw new AppError(409, 'SETTLEMENT_EXCEEDS_DEBT', `Nominal melebihi sisa utang (${rupiah(max)}).`, { max });
    }
    return null;
  }

  /** Pengajuan (`pending`) atau catat penerimaan (`confirmed`). ID dari aplikasi, seperti pembelian. */
  private async save(
    member: HouseholdMember,
    input: NewSettlement,
    status: 'pending' | 'confirmed',
    proofPath: string | null = null,
  ) {
    const { householdId, userId } = member;
    const { id, fromUserId, toUserId, amount } = input;
    try {
      return await inHousehold(this.prisma, member, async (tx) =>
        (await this.precheck(tx, member, input)) ??
        tx.settlement.create({
          data: {
            id,
            householdId,
            fromUserId,
            toUserId,
            amount,
            status,
            proofPath,
            createdBy: userId,
            respondedAt: status === 'confirmed' ? new Date() : null,
          },
        }),
      true);
    } catch (error) {
      // ID yang sama dikirim bersamaan ke dua household berbeda.
      if (isUniqueViolation(error)) throw duplicateId();
      throw error;
    }
  }

  /**
   * Bukti diunggah di luar kunci household. Penolakan murah diperiksa dulu supaya tidak ada unggahan
   * sia-sia; file yang kalah (ditolak, atau kiriman ulang yang bukti pertamanya sudah ada) dihapus lagi.
   */
  async create(member: HouseholdMember, { id, toUserId, amount }: CreateSettlementDto, file?: { buffer: Buffer }) {
    const input = { id, fromUserId: member.userId, toUserId, amount };
    if (!file) return settlementView(await this.save(member, input, 'pending'));

    const { contentType, ext } = inspectProof(file.buffer);
    const early = await this.precheck(this.prisma, member, input);
    if (early) return settlementView(early);

    const path = newProofPath(member.householdId, ext);
    await this.storage.upload(path, file.buffer, contentType);
    let saved: Settlement;
    try {
      saved = await this.save(member, input, 'pending', path);
    } catch (error) {
      await this.storage.remove([path]);
      throw error;
    }
    if (saved.proofPath !== path) await this.storage.remove([path]);
    return settlementView(saved);
  }

  async cash(member: HouseholdMember, { id, fromUserId, amount }: CashSettlementDto) {
    return settlementView(await this.save(member, { id, fromUserId, toUserId: member.userId, amount }, 'confirmed'));
  }

  /** Hanya pembayar dan penerima yang tahu pelunasan ini ada, owner pun tidak. */
  private async find(tx: Prisma.TransactionClient, { householdId, userId }: HouseholdMember, id: string) {
    const settlement = isUUID(id)
      ? await tx.settlement.findFirst({
          where: { id, householdId, OR: [{ fromUserId: userId }, { toUserId: userId }] },
        })
      : null;
    if (!settlement) throw notFound();
    return settlement;
  }

  /** Konfirmasi (`reason` null) atau tolak. Diterima walaupun utangnya sudah mengecil (API.md). */
  respond(member: HouseholdMember, id: string, reason: string | null) {
    return inHousehold(this.prisma, member, async (tx) => {
      const settlement = await this.find(tx, member, id);
      if (settlement.toUserId !== member.userId) {
        throw new AppError(403, 'FORBIDDEN', 'Hanya penerima yang bisa menanggapi pengajuan ini.');
      }
      const { count } = await tx.settlement.updateMany({
        where: { id, status: 'pending' },
        data: {
          status: reason === null ? 'confirmed' : 'rejected',
          rejectReason: reason,
          respondedAt: new Date(),
        },
      });
      if (count === 0) throw notPending();
      return settlementView(await tx.settlement.findUniqueOrThrow({ where: { id } }));
    }, true);
  }

  /** Pengajuan yang dibatalkan dihapus beserta file buktinya, setelah transaksi berhasil (ERD). */
  async cancel(member: HouseholdMember, id: string) {
    const proofPath = await inHousehold(this.prisma, member, async (tx) => {
      const settlement = await this.find(tx, member, id);
      if (settlement.fromUserId !== member.userId) {
        throw new AppError(403, 'FORBIDDEN', 'Hanya pembayar yang bisa membatalkan pengajuan ini.');
      }
      const { count } = await tx.settlement.deleteMany({ where: { id, status: 'pending' } });
      if (count === 0) throw notPending();
      return settlement.proofPath;
    }, true);
    if (proofPath) await this.storage.remove([proofPath]);
  }

  /** Pembayar dan penerima (termasuk mantan anggota Aktif+, B22). Yang lain: `SETTLEMENT_NOT_FOUND`. */
  async proof(member: HouseholdMember, id: string) {
    const { proofPath } = await this.find(this.prisma, member, id);
    if (!proofPath) throw new AppError(404, 'PROOF_NOT_FOUND', 'Pengajuan ini tidak punya bukti transfer.');
    return { url: await this.storage.signedUrl(proofPath) };
  }
}
