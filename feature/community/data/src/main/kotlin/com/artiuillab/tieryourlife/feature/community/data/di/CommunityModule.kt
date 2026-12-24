package com.artiuillab.tieryourlife.feature.community.data.di

import android.content.Context
import androidx.room.Room
import com.artiuillab.tieryourlife.core.network.ProxyRetrofit
import com.artiuillab.tieryourlife.feature.community.data.admin.StoredAdminWaiting
import com.artiuillab.tieryourlife.feature.community.data.cache.FeedCacheDao
import com.artiuillab.tieryourlife.feature.community.data.cache.FeedCacheDatabase
import com.artiuillab.tieryourlife.feature.community.data.cache.RoomCommunityFeedCache
import com.artiuillab.tieryourlife.feature.community.data.cache.RoomOpenedLists
import com.artiuillab.tieryourlife.feature.community.data.cache.RoomSectionStore
import com.artiuillab.tieryourlife.feature.community.data.cache.SystemCommunityNetwork
import com.artiuillab.tieryourlife.feature.community.data.picture.StorageSectionPictures
import com.artiuillab.tieryourlife.feature.community.data.remote.StartedApi
import com.artiuillab.tieryourlife.feature.community.data.remote.api.CommunityAdminApi
import com.artiuillab.tieryourlife.feature.community.data.remote.api.CommunityApi
import com.artiuillab.tieryourlife.feature.community.data.remote.api.HeldUpdatesApi
import com.artiuillab.tieryourlife.feature.community.data.repository.RetrofitCommunityAdmin
import com.artiuillab.tieryourlife.feature.community.data.repository.RetrofitCommunityRepository
import com.artiuillab.tieryourlife.feature.community.data.repository.RetrofitHeldUpdates
import com.artiuillab.tieryourlife.feature.community.data.starter.HouseStarterCards
import com.artiuillab.tieryourlife.feature.community.data.sync.StartedListsSync
import com.artiuillab.tieryourlife.feature.community.domain.repository.AdminWaiting
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityAdmin
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityClock
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityFeedCache
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityNetwork
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.repository.FirstScreens
import com.artiuillab.tieryourlife.feature.community.domain.repository.HeldUpdates
import com.artiuillab.tieryourlife.feature.community.domain.repository.KeptSectionCatalog
import com.artiuillab.tieryourlife.feature.community.domain.repository.OpenedLists
import com.artiuillab.tieryourlife.feature.community.domain.repository.SectionCatalog
import com.artiuillab.tieryourlife.feature.community.domain.repository.SectionPictures
import com.artiuillab.tieryourlife.feature.community.domain.repository.SectionStore
import com.artiuillab.tieryourlife.feature.community.domain.repository.StartedSync
import com.artiuillab.tieryourlife.feature.community.domain.repository.StarterCards
import com.google.firebase.auth.FirebaseAuth
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CommunityModule {

    @Binds
    @Singleton
    abstract fun bindCommunityRepository(
        implementation: RetrofitCommunityRepository,
    ): CommunityRepository

    @Binds
    @Singleton
    abstract fun bindAdminWaiting(implementation: StoredAdminWaiting): AdminWaiting

    @Binds
    @Singleton
    abstract fun bindCommunityFeedCache(implementation: RoomCommunityFeedCache): CommunityFeedCache

    @Binds
    @Singleton
    abstract fun bindOpenedLists(implementation: RoomOpenedLists): OpenedLists

    @Binds
    @Singleton
    abstract fun bindCommunityNetwork(implementation: SystemCommunityNetwork): CommunityNetwork

    @Binds
    @Singleton
    abstract fun bindStarterCards(implementation: HouseStarterCards): StarterCards

    @Binds
    @Singleton
    abstract fun bindSectionStore(implementation: RoomSectionStore): SectionStore

    @Binds
    @Singleton
    abstract fun bindSectionPictures(implementation: StorageSectionPictures): SectionPictures

    @Binds
    @Singleton
    internal abstract fun bindHeldUpdates(implementation: RetrofitHeldUpdates): HeldUpdates

    @Binds
    @Singleton
    internal abstract fun bindCommunityAdmin(implementation: RetrofitCommunityAdmin): CommunityAdmin

    @Binds
    @Singleton
    abstract fun bindStartedSync(implementation: StartedListsSync): StartedSync

    companion object {
        @Provides
        @Singleton
        fun provideCommunityApi(@ProxyRetrofit retrofit: Retrofit): CommunityApi =
            retrofit.create(CommunityApi::class.java)

        @Provides
        @Singleton
        internal fun provideHeldUpdatesApi(@ProxyRetrofit retrofit: Retrofit): HeldUpdatesApi = retrofit.create(HeldUpdatesApi::class.java)

        @Provides
        @Singleton
        internal fun provideCommunityAdminApi(@ProxyRetrofit retrofit: Retrofit): CommunityAdminApi = retrofit.create(CommunityAdminApi::class.java)

        @Provides
        @Singleton
        fun provideStartedApi(@ProxyRetrofit retrofit: Retrofit): StartedApi =
            retrofit.create(StartedApi::class.java)

        @Provides
        @Singleton
        fun provideFeedCacheDatabase(@ApplicationContext context: Context): FeedCacheDatabase =
            Room.databaseBuilder(context, FeedCacheDatabase::class.java, "community_feed_cache.db")
                // A cache, not anybody's work: a newer version simply starts empty.
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()

        @Provides
        fun provideFeedCacheDao(database: FeedCacheDatabase): FeedCacheDao = database.feedCache()

        @Provides
        fun provideCommunityClock(): CommunityClock = CommunityClock { System.currentTimeMillis() }

        /** One for the whole app, with a scope of its own: a lookup started on one screen outlives it. */
        @Provides
        @Singleton
        fun provideSectionCatalog(
            community: CommunityRepository,
            store: SectionStore,
            clock: CommunityClock,
            auth: FirebaseAuth,
            first: FirstScreens,
        ): SectionCatalog =
            KeptSectionCatalog(community, store, clock, CoroutineScope(SupervisorJob() + Dispatchers.IO), person = auth.uids(), first = first)

        private fun FirebaseAuth.uids(): Flow<String?> = callbackFlow {
            val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.uid) }
            addAuthStateListener(listener)
            awaitClose { removeAuthStateListener(listener) }
        }
    }
}
