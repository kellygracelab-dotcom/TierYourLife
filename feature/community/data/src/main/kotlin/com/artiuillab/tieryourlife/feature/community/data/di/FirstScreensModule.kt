package com.artiuillab.tieryourlife.feature.community.data.di

import com.artiuillab.tieryourlife.feature.community.data.remote.SiteFirstScreens
import com.artiuillab.tieryourlife.feature.community.domain.repository.FirstScreens
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** What a first launch shows before the proxy has answered. */
@Module
@InstallIn(SingletonComponent::class)
internal interface FirstScreensModule {

    @Binds
    @Singleton
    fun bindFirstScreens(implementation: SiteFirstScreens): FirstScreens
}
