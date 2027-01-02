package com.artiuillab.tieryourlife.feature.tier.data.di

import com.artiuillab.tieryourlife.feature.tier.data.repository.RoomCardNotes
import com.artiuillab.tieryourlife.feature.tier.domain.repository.CardNotes
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CardNotesModule {

    @Binds
    @Singleton
    abstract fun bindCardNotes(implementation: RoomCardNotes): CardNotes
}
