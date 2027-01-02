package com.artiuillab.tieryourlife.feature.tier.data.di

import android.content.Context
import androidx.room.Room
import com.artiuillab.tieryourlife.feature.tier.data.local.dao.BoardSyncDao
import com.artiuillab.tieryourlife.feature.tier.data.local.dao.CardNoteDao
import com.artiuillab.tieryourlife.feature.tier.data.local.dao.GuestBoardsDao
import com.artiuillab.tieryourlife.feature.tier.data.local.dao.OwnerDao
import com.artiuillab.tieryourlife.feature.tier.data.local.dao.TierDao
import com.artiuillab.tieryourlife.feature.tier.data.local.database.FORGET_GALLERY_COVERS
import com.artiuillab.tieryourlife.feature.tier.data.local.database.MIGRATION_10_11
import com.artiuillab.tieryourlife.feature.tier.data.local.database.MIGRATION_11_12
import com.artiuillab.tieryourlife.feature.tier.data.local.database.MIGRATION_12_13
import com.artiuillab.tieryourlife.feature.tier.data.local.database.MIGRATION_14_15
import com.artiuillab.tieryourlife.feature.tier.data.local.database.MIGRATION_15_16
import com.artiuillab.tieryourlife.feature.tier.data.local.database.MIGRATION_16_17
import com.artiuillab.tieryourlife.feature.tier.data.local.database.MIGRATION_17_18
import com.artiuillab.tieryourlife.feature.tier.data.local.database.MIGRATION_18_19
import com.artiuillab.tieryourlife.feature.tier.data.local.database.MIGRATION_19_20
import com.artiuillab.tieryourlife.feature.tier.data.local.database.MIGRATION_1_2
import com.artiuillab.tieryourlife.feature.tier.data.local.database.MIGRATION_20_21
import com.artiuillab.tieryourlife.feature.tier.data.local.database.MIGRATION_21_22
import com.artiuillab.tieryourlife.feature.tier.data.local.database.MIGRATION_22_23
import com.artiuillab.tieryourlife.feature.tier.data.local.database.MIGRATION_23_24
import com.artiuillab.tieryourlife.feature.tier.data.local.database.MIGRATION_24_25
import com.artiuillab.tieryourlife.feature.tier.data.local.database.MIGRATION_25_26
import com.artiuillab.tieryourlife.feature.tier.data.local.database.MIGRATION_2_3
import com.artiuillab.tieryourlife.feature.tier.data.local.database.MIGRATION_3_4
import com.artiuillab.tieryourlife.feature.tier.data.local.database.MIGRATION_4_5
import com.artiuillab.tieryourlife.feature.tier.data.local.database.MIGRATION_5_6
import com.artiuillab.tieryourlife.feature.tier.data.local.database.MIGRATION_6_7
import com.artiuillab.tieryourlife.feature.tier.data.local.database.MIGRATION_7_8
import com.artiuillab.tieryourlife.feature.tier.data.local.database.MIGRATION_8_9
import com.artiuillab.tieryourlife.feature.tier.data.local.database.MIGRATION_9_10
import com.artiuillab.tieryourlife.feature.tier.data.local.database.TierDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideTierDatabase(
        @ApplicationContext context: Context,
    ): TierDatabase = Room.databaseBuilder(
        context,
        TierDatabase::class.java,
        DATABASE_NAME,
    )
        .addMigrations(
            MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6,
            MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12,
            MIGRATION_12_13, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20,
            MIGRATION_20_21,
            MIGRATION_21_22,
            MIGRATION_22_23,
            MIGRATION_23_24,
            MIGRATION_24_25,
            MIGRATION_25_26,
        )
        .addCallback(FORGET_GALLERY_COVERS)
        // No destructive fallback of any kind. Opening a newer database with an
        // older build used to drop every table without a word, which turns
        // "you installed the wrong build" into "your library is gone" -- and
        // these boards exist nowhere else. Refusing to open is recoverable by
        // installing the newer build again; a silent wipe is not recoverable at
        // all. Play will not serve an older version over a newer one, so the
        // case this protects is a phone with a developer build on it.
        .build()

    @Provides
    @Singleton
    fun provideTierDao(database: TierDatabase): TierDao = database.tierDao()

    @Provides
    @Singleton
    fun provideBoardSyncDao(database: TierDatabase): BoardSyncDao = database.boardSyncDao()

    @Provides
    @Singleton
    fun provideOwnerDao(database: TierDatabase): OwnerDao = database.ownerDao()

    @Provides
    @Singleton
    fun provideGuestBoardsDao(database: TierDatabase): GuestBoardsDao = database.guestBoardsDao()

    @Provides
    @Singleton
    fun provideCardNoteDao(database: TierDatabase): CardNoteDao = database.cardNoteDao()

    private const val DATABASE_NAME = "tier_your_life.db"
}
