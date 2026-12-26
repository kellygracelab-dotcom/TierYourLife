package com.artiuillab.tieryourlife.feature.community.data.di

import com.artiuillab.tieryourlife.core.network.ProxyRetrofit
import com.artiuillab.tieryourlife.core.network.SiteRetrofit
import com.artiuillab.tieryourlife.feature.community.data.remote.api.RankingLinksApi
import com.artiuillab.tieryourlife.feature.community.data.remote.api.SharedCardsApi
import com.artiuillab.tieryourlife.feature.community.data.repository.DelayedLinkUpkeep
import com.artiuillab.tieryourlife.feature.community.data.repository.SiteRankingLinks
import com.artiuillab.tieryourlife.feature.community.data.repository.SiteSharedRankings
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinkUpkeep
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinks
import com.artiuillab.tieryourlife.feature.community.domain.repository.SharedRankings
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class RankingLinksModule {

    @Binds
    @Singleton
    abstract fun bindRankingLinks(implementation: SiteRankingLinks): RankingLinks

    @Binds
    @Singleton
    abstract fun bindRankingLinkUpkeep(implementation: DelayedLinkUpkeep): RankingLinkUpkeep

    @Binds
    abstract fun bindSharedRankings(implementation: SiteSharedRankings): SharedRankings

    companion object {
        @Provides
        @Singleton
        fun provideRankingLinksApi(@SiteRetrofit retrofit: Retrofit): RankingLinksApi = retrofit.create(RankingLinksApi::class.java)

        @Provides
        @Singleton
        fun provideSharedCardsApi(@ProxyRetrofit retrofit: Retrofit): SharedCardsApi = retrofit.create(SharedCardsApi::class.java)
    }
}
