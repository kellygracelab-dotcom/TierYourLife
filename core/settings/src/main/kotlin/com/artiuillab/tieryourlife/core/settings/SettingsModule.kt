package com.artiuillab.tieryourlife.core.settings

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SettingsModule {

    @Binds
    @Singleton
    abstract fun bindAppPreferences(
        implementation: SharedPreferencesAppPreferences,
    ): AppPreferences

    @Binds
    @Singleton
    abstract fun bindReviewMoments(implementation: OnceReviewMoments): ReviewMoments

    @Binds
    @Singleton
    abstract fun bindSessionAsks(implementation: DailySessionAsks): SessionAsks

    /** Empty until a module keeps something of the person's own. */
    @Multibinds
    abstract fun personalData(): Set<PersonalData>
}
