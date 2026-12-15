import { Module } from '@nestjs/common';
import { AuthModule } from './auth/auth.module.js';
import { BalancesModule } from './balances/balances.module.js';
import { CatalogModule } from './catalog/catalog.module.js';
import { HealthModule } from './health/health.module.js';
import { HouseholdsModule } from './households/households.module.js';
import { ItemsModule } from './items/items.module.js';
import { PrismaModule } from './prisma/prisma.module.js';
import { PurchasesModule } from './purchases/purchases.module.js';
import { SettlementsModule } from './settlements/settlements.module.js';
import { ShoppingListModule } from './shopping-list/shopping-list.module.js';

@Module({
  imports: [
    PrismaModule,
    AuthModule,
    CatalogModule,
    HouseholdsModule,
    ItemsModule,
    ShoppingListModule,
    PurchasesModule,
    BalancesModule,
    SettlementsModule,
    HealthModule,
  ],
})
export class AppModule {}
