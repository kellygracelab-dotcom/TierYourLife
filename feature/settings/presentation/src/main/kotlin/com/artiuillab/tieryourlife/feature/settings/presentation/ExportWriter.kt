package com.artiuillab.tieryourlife.feature.settings.presentation

import android.content.Context
import androidx.core.net.toUri
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Writes an export into the document the person chose, named by its address. */
fun interface ExportWriter {
    suspend fun write(destination: String, text: String)
}

/** Off the main thread: a slow document provider must not hold the screen. */
class DocumentExportWriter @Inject constructor(@ApplicationContext private val context: Context) : ExportWriter {
    override suspend fun write(destination: String, text: String) = withContext(Dispatchers.IO) {
        // "wt": a second try over a half-written file starts it afresh.
        val stream = context.contentResolver.openOutputStream(destination.toUri(), "wt") ?: error("No stream for the export")
        stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class ExportModule {
    @Binds
    abstract fun bindExportWriter(implementation: DocumentExportWriter): ExportWriter
}
