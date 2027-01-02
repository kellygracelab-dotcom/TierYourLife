package com.artiuillab.tieryourlife.feature.community.data.di

import com.artiuillab.tieryourlife.core.network.ProxyRetrofit
import com.artiuillab.tieryourlife.feature.community.data.remote.api.ListNotesApi
import com.artiuillab.tieryourlife.feature.community.data.repository.RetrofitPublishedNotes
import com.artiuillab.tieryourlife.feature.community.data.repository.RetrofitStaffCardTexts
import com.artiuillab.tieryourlife.feature.community.domain.repository.PublishedNotes
import com.artiuillab.tieryourlife.feature.community.domain.repository.StaffCardTexts
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

/** The words on the cards of published lists. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class ListNotesModule {

    @Binds
    @Singleton
    abstract fun bindPublishedNotes(implementation: RetrofitPublishedNotes): PublishedNotes

    @Binds
    abstract fun bindStaffCardTexts(implementation: RetrofitStaffCardTexts): StaffCardTexts

    companion object {
        @Provides
        @Singleton
        fun provideListNotesApi(@ProxyRetrofit retrofit: Retrofit): ListNotesApi = retrofit.create(ListNotesApi::class.java)
    }
}
