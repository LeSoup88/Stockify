import { Module } from '@nestjs/common';
import { ShoppingListController } from './shopping-list.controller.js';
import { ShoppingListService } from './shopping-list.service.js';

@Module({ controllers: [ShoppingListController], providers: [ShoppingListService] })
export class ShoppingListModule {}
