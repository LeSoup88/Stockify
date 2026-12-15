import { Injectable } from '@nestjs/common';
import { isUUID } from 'class-validator';
import { AppError } from '../common/app-error.js';
import type { HouseholdMember } from '../generated/prisma/client.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { personOf, purchaseDetails, purchaseView } from '../purchases/purchase-view.js';
import { balancesOf, pendingOf } from './open-balances.js';

const sum = (numbers: number[]) => numbers.reduce((a, b) => a + b, 0);

@Injectable()
export class BalancesService {
  constructor(private readonly prisma: PrismaService) {}

  /**
   * Semua anggota aktif, ditambah mantan anggota yang urusannya denganku belum selesai. Mantan
   * anggota sendiri tidak boleh melihat daftar anggota, jadi hanya orang yang belum selesai (B22).
   */
  async list({ householdId, userId, leftAt }: HouseholdMember) {
    const [balances, pending] = await Promise.all([
      balancesOf(this.prisma, householdId, userId),
      this.prisma.settlement.findMany({
        where: pendingOf(householdId, userId),
        orderBy: { createdAt: 'asc' },
      }),
    ]);
    const unsettled = [
      ...[...balances].flatMap(([id, balance]) => (balance === 0 ? [] : [id])),
      ...pending.flatMap(({ fromUserId, toUserId }) => [fromUserId, toUserId]),
    ];
    const users = await this.prisma.user.findMany({
      where: {
        id: { not: userId },
        OR: [
          { id: { in: unsettled } },
          ...(leftAt ? [] : [{ memberships: { some: { householdId, leftAt: null } } }]),
        ],
      },
      include: { memberships: { where: { householdId, leftAt: null } } },
    });
    const people = users
      .map((user) => ({
        ...personOf(user),
        isActive: user.memberships.length > 0,
        balance: balances.get(user.id) ?? 0,
      }))
      .sort((a, b) => Math.abs(b.balance) - Math.abs(a.balance) || a.name.localeCompare(b.name, 'id'));
    return {
      receivable: sum(people.map(({ balance }) => Math.max(balance, 0))),
      debt: sum(people.map(({ balance }) => Math.max(-balance, 0))),
      people,
      pending: pending.map(({ id, fromUserId, toUserId, amount, createdAt, proofPath }) => ({
        id,
        fromUserId,
        toUserId,
        amount,
        createdAt,
        hasProof: proofPath !== null,
      })),
    };
  }

  /** `amount` di riwayat searah dengan `balance`, jadi jumlahnya sama dengan saldonya. */
  async get({ householdId, userId, leftAt }: HouseholdMember, otherId: string) {
    const notFound = () => new AppError(404, 'MEMBER_NOT_FOUND', 'Anggota tidak ditemukan.');
    const other =
      isUUID(otherId) && otherId !== userId
        ? await this.prisma.user.findFirst({
            where: { id: otherId, memberships: { some: { householdId } } },
            include: { memberships: { where: { householdId, leftAt: null } } },
          })
        : null;
    if (!other) throw notFound();

    const pair = [userId, other.id];
    const owes = (id: string) => ({ some: { userId: id, amount: { gt: 0 } } });
    const [balances, purchases, settlements] = await Promise.all([
      balancesOf(this.prisma, householdId, userId),
      // shortcut: seluruh riwayat dikirim sekaligus, beri halaman jika berdua sudah punya ribuan struk.
      this.prisma.purchase.findMany({
        where: {
          householdId,
          OR: [
            { payerId: userId, shares: owes(other.id) },
            { payerId: other.id, shares: owes(userId) },
          ],
        },
        include: purchaseDetails,
      }),
      this.prisma.settlement.findMany({
        where: { householdId, fromUserId: { in: pair }, toUserId: { in: pair } },
      }),
    ]);

    const history = [
      ...purchases.map((purchase) => {
        const iPaid = purchase.payerId === userId;
        const debtor = iPaid ? other.id : userId;
        const share = purchase.shares.find((s) => s.userId === debtor)?.amount ?? 0;
        return {
          type: 'purchase' as const,
          id: purchase.id,
          date: purchase.purchasedAt,
          amount: iPaid ? share : -share,
          lines: purchaseView(purchase, userId).lines,
        };
      }),
      ...settlements.map(({ id, fromUserId, amount, status, createdAt, rejectReason, proofPath }) => ({
        type: 'settlement' as const,
        id,
        date: createdAt,
        amount: fromUserId === userId ? amount : -amount,
        status,
        rejectReason,
        hasProof: proofPath !== null,
      })),
    ].sort((a, b) => b.date.getTime() - a.date.getTime());
    // Orang yang tidak pernah berurusan dengannya tidak terungkap ke mantan anggota.
    if (leftAt && history.length === 0) throw notFound();
    return {
      person: { ...personOf(other), isActive: other.memberships.length > 0 },
      balance: balances.get(other.id) ?? 0,
      history,
    };
  }
}
