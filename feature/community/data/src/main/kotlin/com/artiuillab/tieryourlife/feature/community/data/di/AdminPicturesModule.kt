package com.artiuillab.tieryourlife.feature.community.data.di

import com.artiuillab.tieryourlife.core.network.ProxyRetrofit
import com.artiuillab.tieryourlife.feature.community.data.remote.api.AdminPicturesApi
import com.artiuillab.tieryourlife.feature.community.data.repository.RetrofitAdminPictures
import com.artiuillab.tieryourlife.feature.community.domain.repository.AdminPictures
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

/** The admin's Pictures tab. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class AdminPicturesModule {

    @Binds
    @Singleton
    abstract fun bindAdminPictures(implementation: RetrofitAdminPictures): AdminPictures

    companion object {
        @Provides
        @Singleton
        fun provideAdminPicturesApi(@ProxyRetrofit retrofit: Retrofit): AdminPicturesApi = retrofit.create(AdminPicturesApi::class.java)
    }
}
