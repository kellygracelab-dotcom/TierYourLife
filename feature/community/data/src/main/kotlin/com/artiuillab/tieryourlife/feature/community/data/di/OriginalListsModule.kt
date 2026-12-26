package com.artiuillab.tieryourlife.feature.community.data.di

import com.artiuillab.tieryourlife.feature.community.data.starter.QuietOriginalLists
import com.artiuillab.tieryourlife.feature.community.domain.repository.OriginalLists
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class OriginalListsModule {

    @Binds
    abstract fun bindOriginalLists(implementation: QuietOriginalLists): OriginalLists
}
