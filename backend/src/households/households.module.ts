import { Module } from '@nestjs/common';
import { StorageModule } from '../storage/storage.module.js';
import { HouseholdsController } from './households.controller.js';
import { HouseholdsService } from './households.service.js';

@Module({ imports: [StorageModule], controllers: [HouseholdsController], providers: [HouseholdsService] })
export class HouseholdsModule {}
