package com.artiuillab.tieryourlife.feature.tier.data.words

import android.content.Context
import android.util.AtomicFile
import com.artiuillab.tieryourlife.feature.community.domain.model.CopyWords
import com.artiuillab.tieryourlife.feature.community.domain.model.Reworded
import com.artiuillab.tieryourlife.feature.community.domain.model.TierWords
import com.artiuillab.tieryourlife.feature.tier.data.local.dao.GuestBoardsDao
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The words found for each copy when it was last opened, in the one language they were found for: what the tiles say,
 * and a copy whose list cannot be reached. All of them may be lost; opening the copy finds them again.
 */
@Singleton
class FileCopyWords internal constructor(
    file: File,
    private val everyBoard: suspend () -> List<String>,
) {
    @Inject
    constructor(@ApplicationContext context: Context, boards: GuestBoardsDao) :
        this(File(context.filesDir, "copy-words.json"), boards::everyBoardUid)

    private val file = AtomicFile(file)
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Mutex()
    private var read: Map<String, WordsRecord>? = null

    /** Null where none were looked for in [locale] yet. */
    suspend fun of(uid: String, locale: String): CopyWords? = lock.withLock { all()[uid]?.takeIf { it.locale == locale }?.words() }

    /** Whether the copy reads differently for it. */
    suspend fun keep(uid: String, locale: String, words: CopyWords): Boolean = lock.withLock {
        val before = all()
        val known = before[uid]?.takeIf { it.locale == locale }
        val record = WordsRecord.of(locale, words)
        if (known == record) return@withLock false
        val boards = everyBoard().toSet()
        val next = before.filterKeys { it in boards } + (uid to record)
        read = next
        withContext(Dispatchers.IO) { write(next) }
        known?.words() ?: CopyWords() != words
    }

    private suspend fun all(): Map<String, WordsRecord> = read ?: withContext(Dispatchers.IO) {
        runCatching { json.decodeFromString<Map<String, WordsRecord>>(file.readFully().toString(Charsets.UTF_8)) }.getOrDefault(emptyMap())
    }.also { read = it }

    private fun write(records: Map<String, WordsRecord>) {
        try {
            val stream = file.startWrite()
            try {
                stream.write(json.encodeToString(records).toByteArray())
                file.finishWrite(stream)
            } catch (error: IOException) {
                file.failWrite(stream)
                throw error
            }
        } catch (error: IOException) {
            Timber.w(error, "Keeping a copy's words failed")
        }
    }
}

@Serializable
private data class WordsRecord(
    val locale: String,
    val title: PairRecord? = null,
    val cards: Map<String, PairRecord> = emptyMap(),
    val labels: Map<String, PairRecord> = emptyMap(),
    val captions: Map<String, PairRecord> = emptyMap(),
) {
    fun words() = CopyWords(
        title = title?.pair(),
        cards = cards.mapValues { it.value.pair() },
        tiers = (labels.keys + captions.keys).associateWith { TierWords(labels[it]?.pair(), captions[it]?.pair()) },
    )

    companion object {
        fun of(locale: String, words: CopyWords) = WordsRecord(
            locale = locale,
            title = words.title?.let(PairRecord::of),
            cards = words.cards.mapValues { PairRecord.of(it.value) },
            labels = words.tiers.pairs { it.label },
            captions = words.tiers.pairs { it.caption },
        )

        private fun Map<String, TierWords>.pairs(of: (TierWords) -> Reworded?): Map<String, PairRecord> =
            mapNotNull { (uid, tier) -> of(tier)?.let { uid to PairRecord.of(it) } }.toMap()
    }
}

@Serializable
private data class PairRecord(val saved: String, val shown: String) {
    fun pair() = Reworded(saved, shown)

    companion object {
        fun of(pair: Reworded) = PairRecord(pair.saved, pair.shown)
    }
}
