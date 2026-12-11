package com.artiuillab.tieryourlife.feature.account.data.di

import com.artiuillab.tieryourlife.core.network.ProxyRetrofit
import com.artiuillab.tieryourlife.core.network.PublicRulesGate
import com.artiuillab.tieryourlife.feature.account.data.remote.AccountApi
import com.artiuillab.tieryourlife.feature.account.data.remote.FacePhotoApi
import com.artiuillab.tieryourlife.feature.account.data.remote.RulesApi
import com.artiuillab.tieryourlife.feature.account.data.remote.SettingsApi
import com.artiuillab.tieryourlife.feature.account.data.repository.FirebaseAccountRepository
import com.artiuillab.tieryourlife.feature.account.data.repository.RetrofitAccountErasure
import com.artiuillab.tieryourlife.feature.account.data.repository.StorageFacePhotos
import com.artiuillab.tieryourlife.feature.account.data.settings.ProxyFacePhotoSlot
import com.artiuillab.tieryourlife.feature.account.data.settings.ProxyPublicRules
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountErasure
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.repository.BeforeSignOut
import com.artiuillab.tieryourlife.feature.account.domain.repository.FacePhotoSlot
import com.artiuillab.tieryourlife.feature.account.domain.repository.FacePhotos
import com.artiuillab.tieryourlife.feature.account.domain.repository.PublicRulesConsent
import com.google.firebase.auth.FirebaseAuth
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AccountModule {

    /** None until a module has something to let go of as the account signs out. */
    @Multibinds
    abstract fun beforeSignOut(): Set<BeforeSignOut>

    @Binds
    @Singleton
    abstract fun bindAccountRepository(implementation: FirebaseAccountRepository): AccountRepository

    @Binds
    @Singleton
    abstract fun bindAccountErasure(implementation: RetrofitAccountErasure): AccountErasure

    @Binds
    @Singleton
    abstract fun bindFacePhotos(implementation: StorageFacePhotos): FacePhotos

    @Binds
    abstract fun bindFacePhotoSlot(implementation: ProxyFacePhotoSlot): FacePhotoSlot

    @Binds
    abstract fun bindPublicRulesGate(implementation: ProxyPublicRules): PublicRulesGate

    @Binds
    abstract fun bindPublicRulesConsent(implementation: ProxyPublicRules): PublicRulesConsent

    companion object {
        @Provides
        @Singleton
        fun provideFirebaseAuth(): FirebaseAuth = FirebaseAuth.getInstance()

        @Provides
        @Singleton
        fun provideAccountApi(@ProxyRetrofit retrofit: Retrofit): AccountApi =
            retrofit.create(AccountApi::class.java)

        @Provides
        @Singleton
        fun provideSettingsApi(@ProxyRetrofit retrofit: Retrofit): SettingsApi =
            retrofit.create(SettingsApi::class.java)

        @Provides
        fun provideRulesApi(@ProxyRetrofit retrofit: Retrofit): RulesApi =
            retrofit.create(RulesApi::class.java)

        @Provides
        fun provideFacePhotoApi(@ProxyRetrofit retrofit: Retrofit): FacePhotoApi =
            retrofit.create(FacePhotoApi::class.java)
    }
}
