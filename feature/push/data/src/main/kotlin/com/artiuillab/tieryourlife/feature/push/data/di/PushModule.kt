package com.artiuillab.tieryourlife.feature.push.data.di

import com.artiuillab.tieryourlife.core.network.ProxyRetrofit
import com.artiuillab.tieryourlife.feature.account.domain.repository.BeforeSignOut
import com.artiuillab.tieryourlife.feature.push.data.AndroidPushAsks
import com.artiuillab.tieryourlife.feature.push.data.AndroidPushSettings
import com.artiuillab.tieryourlife.feature.push.data.FirebasePushTokens
import com.artiuillab.tieryourlife.feature.push.data.PushRegistrar
import com.artiuillab.tieryourlife.feature.push.data.PushTokens
import com.artiuillab.tieryourlife.feature.push.data.RemoteSearchWaits
import com.artiuillab.tieryourlife.feature.push.data.remote.PushApi
import com.artiuillab.tieryourlife.feature.push.domain.PushAsks
import com.artiuillab.tieryourlife.feature.push.domain.PushSettings
import com.artiuillab.tieryourlife.feature.push.domain.SearchWaits
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PushModule {

    @Binds
    abstract fun bindPushSettings(implementation: AndroidPushSettings): PushSettings

    @Binds
    abstract fun bindPushTokens(implementation: FirebasePushTokens): PushTokens

    @Binds
    abstract fun bindPushAsks(implementation: AndroidPushAsks): PushAsks

    @Binds
    abstract fun bindSearchWaits(implementation: RemoteSearchWaits): SearchWaits

    /** The phone stops being the account's before the account stops being signed in. */
    @Binds
    @IntoSet
    abstract fun letGoOfThePhone(registrar: PushRegistrar): BeforeSignOut

    companion object {
        @Provides
        @Singleton
        fun providePushApi(@ProxyRetrofit retrofit: Retrofit): PushApi = retrofit.create(PushApi::class.java)
    }
}
