import { Injectable } from '@nestjs/common';
import { isUUID } from 'class-validator';
import { balancesOf } from '../balances/open-balances.js';
import { AppError } from '../common/app-error.js';
import { householdNotFound } from '../common/household.guard.js';
import { inHousehold } from '../common/household-lock.js';
import { isUniqueViolation } from '../common/prisma-errors.js';
import type { HouseholdMember, Prisma, Settlement } from '../generated/prisma/client.js';
import { PrismaService } from '../prisma/prisma.service.js';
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
});

type NewSettlement = { id: string; fromUserId: string; toUserId: string; amount: number };

@Injectable()
export class SettlementsService {
  constructor(private readonly prisma: PrismaService) {}

  /**
   * Guard memeriksa sebelum antrean, jadi diperiksa ulang di dalam transaksi.
   * shortcut: hanya anggota aktif; tahap 5 melonggarkan ini menjadi Aktif+ (B22).
   */
  private async assertMember(tx: Prisma.TransactionClient, { householdId, userId }: HouseholdMember) {
    const active = await tx.householdMember.count({ where: { householdId, userId, leftAt: null } });
    if (active === 0) throw householdNotFound();
  }

  /** Pengajuan (`pending`) atau catat penerimaan (`confirmed`). ID dari aplikasi, seperti pembelian. */
  private async save(
    member: HouseholdMember,
    { id, fromUserId, toUserId, amount }: NewSettlement,
    status: 'pending' | 'confirmed',
  ) {
    const { householdId, userId } = member;
    try {
      const saved = await inHousehold(this.prisma, householdId, async (tx) => {
        await this.assertMember(tx, member);
        // Diperiksa paling awal: kiriman ulang tetap berhasil walaupun saldonya sudah berubah.
        const existing = await tx.settlement.findUnique({ where: { id } });
        if (existing) {
          if (existing.householdId !== householdId || existing.createdBy !== userId) throw duplicateId();
          return existing;
        }

        // B12: satu pengajuan menunggu per arah. Untuk catat penerimaan, pengajuannya ditanggapi dulu.
        const pending = await tx.settlement.count({
          where: { householdId, fromUserId, toUserId, status: 'pending' },
        });
        if (pending > 0) throw pendingExists();

        const debt = -((await balancesOf(tx, householdId, fromUserId)).get(toUserId) ?? 0);
        if (amount > debt) {
          const max = Math.max(debt, 0);
          throw new AppError(409, 'SETTLEMENT_EXCEEDS_DEBT', `Nominal melebihi sisa utang (${rupiah(max)}).`, { max });
        }

        return tx.settlement.create({
          data: {
            id,
            householdId,
            fromUserId,
            toUserId,
            amount,
            status,
            createdBy: userId,
            respondedAt: status === 'confirmed' ? new Date() : null,
          },
        });
      });
      return settlementView(saved);
    } catch (error) {
      // ID yang sama dikirim bersamaan ke dua household berbeda.
      if (isUniqueViolation(error)) throw duplicateId();
      throw error;
    }
  }

  create(member: HouseholdMember, { id, toUserId, amount }: CreateSettlementDto) {
    return this.save(member, { id, fromUserId: member.userId, toUserId, amount }, 'pending');
  }

  cash(member: HouseholdMember, { id, fromUserId, amount }: CashSettlementDto) {
    return this.save(member, { id, fromUserId, toUserId: member.userId, amount }, 'confirmed');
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
    return inHousehold(this.prisma, member.householdId, async (tx) => {
      await this.assertMember(tx, member);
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
    });
  }

  /** Pengajuan yang dibatalkan dihapus (ERD). */
  cancel(member: HouseholdMember, id: string) {
    return inHousehold(this.prisma, member.householdId, async (tx) => {
      await this.assertMember(tx, member);
      const settlement = await this.find(tx, member, id);
      if (settlement.fromUserId !== member.userId) {
        throw new AppError(403, 'FORBIDDEN', 'Hanya pembayar yang bisa membatalkan pengajuan ini.');
      }
      const { count } = await tx.settlement.deleteMany({ where: { id, status: 'pending' } });
      if (count === 0) throw notPending();
    });
  }
}
