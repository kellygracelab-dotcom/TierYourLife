package com.artiuillab.tieryourlife.feature.tier.domain.sync

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onSubscription
import java.io.File

/**
 * Told of each picture that has come down from the account, by its path. A
 * tile drawn before its picture was here waits on this to draw it: the
 * address on the card never changes, so nothing else would ask again.
 */
object PicturesArrived {

    private const val KEPT_FOR_A_SLOW_SCREEN = 256

    private val paths = MutableSharedFlow<String>(extraBufferCapacity = KEPT_FOR_A_SLOW_SCREEN, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    fun tell(path: String) {
        paths.tryEmit(path)
    }

    /** Returns once the picture at [path] is on this phone, at once when it already is. */
    suspend fun await(path: String) {
        paths.onSubscription { if (File(path).length() > 0) emit(path) }.first { it == path }
    }
}
