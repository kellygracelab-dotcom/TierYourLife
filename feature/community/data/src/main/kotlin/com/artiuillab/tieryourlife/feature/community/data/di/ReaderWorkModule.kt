package com.artiuillab.tieryourlife.feature.community.data.di

import com.artiuillab.tieryourlife.feature.community.data.cache.FileRankingDrafts
import com.artiuillab.tieryourlife.feature.community.data.cache.FileUnsavedRankings
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingDrafts
import com.artiuillab.tieryourlife.feature.community.domain.repository.UnsavedRankings
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** What a reader did with somebody else's list, kept on the device. */
@Module
@InstallIn(SingletonComponent::class)
abstract class ReaderWorkModule {

    @Binds
    @Singleton
    abstract fun bindRankingDrafts(implementation: FileRankingDrafts): RankingDrafts

    @Binds
    @Singleton
    abstract fun bindUnsavedRankings(implementation: FileUnsavedRankings): UnsavedRankings
}
