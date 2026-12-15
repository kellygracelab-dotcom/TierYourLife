package com.artiuillab.tieryourlife.feature.tier.data.di

import com.google.firebase.storage.FirebaseStorage
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object PictureVaultModule {

    @Provides
    @Singleton
    fun provideFirebaseStorage(): FirebaseStorage = FirebaseStorage.getInstance().withBoundedRetries()
}

/**
 * Storage keeps retrying a failing upload for ten minutes, and a cancelled one did not always stop
 * (QA 15.12, D-A4: 534 tries after Update had given up). A minute is enough to ride out a blip.
 */
internal fun FirebaseStorage.withBoundedRetries(): FirebaseStorage = apply { maxUploadRetryTimeMillis = UPLOAD_RETRIES_MS }

internal const val UPLOAD_RETRIES_MS = 60_000L
