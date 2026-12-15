import { Module } from '@nestjs/common';
import { StorageModule } from '../storage/storage.module.js';
import { SettlementsController } from './settlements.controller.js';
import { SettlementsService } from './settlements.service.js';

@Module({ imports: [StorageModule], controllers: [SettlementsController], providers: [SettlementsService] })
export class SettlementsModule {}
