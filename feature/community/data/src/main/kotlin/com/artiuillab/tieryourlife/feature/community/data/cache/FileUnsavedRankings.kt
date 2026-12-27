package com.artiuillab.tieryourlife.feature.community.data.cache

import android.content.Context
import android.util.AtomicFile
import androidx.core.net.toUri
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.CoverFocusDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedAttributionDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.toDomain
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.toDto
import com.artiuillab.tieryourlife.feature.community.domain.repository.UnsavedRanking
import com.artiuillab.tieryourlife.feature.community.domain.repository.UnsavedRankings
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItemSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * One file for each list a reader has not saved, named by the account and the list. A photo picked for a card
 * is copied in beside them, since the gallery lends it only while the app runs, and named by a file: address,
 * which saving the board copies as it does a gallery's.
 */
@Singleton
class FileUnsavedRankings internal constructor(
    private val directory: File,
    private val scope: CoroutineScope,
    private val openPhoto: (String) -> InputStream?,
) : UnsavedRankings {

    @Inject
    constructor(@ApplicationContext context: Context) : this(
        directory = File(context.filesDir, "unsaved-rankings"),
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
        openPhoto = { context.contentResolver.openInputStream(it.toUri()) },
    )

    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Mutex()
    private val pictures = File(directory, "pictures")

    /** The latest of each list handed over and not written yet; a run of moves is written once. */
    private val waiting = LinkedHashMap<String, UnsavedRanking?>()

    /** Gallery photos copied in this run, by the gallery's address. */
    private val copied = mutableMapOf<String, String>()
    private var swept = false

    override suspend fun read(listId: String, owner: String?): UnsavedRanking? = lock.withLock {
        withContext(Dispatchers.IO) {
            writeWaiting()
            sweepPictures()
            recordIn(fileFor(owner, listId))?.toDomain()
        }
    }

    override fun keep(listId: String, owner: String?, ranking: UnsavedRanking?) {
        synchronized(waiting) { waiting[keyOf(owner, listId)] = ranking }
        scope.launch { lock.withLock { withContext(Dispatchers.IO) { writeWaiting() } } }
    }

    private fun writeWaiting() {
        while (true) {
            val (key, ranking) = synchronized(waiting) {
                val next = waiting.entries.firstOrNull() ?: return
                (next.key to next.value).also { waiting.remove(next.key) }
            }
            val file = AtomicFile(File(directory, key + SUFFIX))
            if (ranking == null) file.delete() else write(file, ranking)
        }
    }

    private fun write(file: AtomicFile, ranking: UnsavedRanking) {
        try {
            if (!directory.isDirectory && !directory.mkdirs()) throw IOException("No folder for what was not saved")
            val encoded = json.encodeToString(UnsavedRecord.of(ranking, ::photoKept)).toByteArray()
            val stream = file.startWrite()
            try {
                stream.write(encoded)
                file.finishWrite(stream)
            } catch (error: IOException) {
                file.failWrite(stream)
                throw error
            }
        } catch (error: IOException) {
            Timber.w(error, "Keeping an unsaved ranking failed")
        }
    }

    /** A picture's address as it can be opened after a restart; null for a photo that would not copy. */
    private fun photoKept(address: String): String? =
        if (address.startsWith("content://")) copied[address] ?: copyIn(address) else address

    private fun copyIn(address: String): String? {
        val target = File(pictures, UUID.randomUUID().toString())
        return try {
            pictures.mkdirs()
            val input = openPhoto(address) ?: return null
            input.use { source -> target.outputStream().use { source.copyTo(it) } }
            (FILE_SCHEME + target.absolutePath).also { copied[address] = it }
        } catch (error: IOException) {
            Timber.w(error, "Keeping a picked photo failed")
            target.delete()
            null
        } catch (error: SecurityException) {
            Timber.w(error, "The gallery no longer lends a picked photo")
            target.delete()
            null
        }
    }

    /** Photos of rankings let go, once a run and before any of its own: until then an Undo may still show one. */
    private fun sweepPictures() {
        if (swept) return
        swept = true
        val kept = pictures.listFiles().orEmpty()
        if (kept.isEmpty() || copied.isNotEmpty()) return
        val records = directory.listFiles { file -> file.name.endsWith(SUFFIX) }.orEmpty().map { recordIn(AtomicFile(it)) }
        // One that did not read may still name some of them.
        if (records.any { it == null }) return
        val used = records.filterNotNull().flatMap { it.tiers }.flatMap { it.items }.mapNotNullTo(mutableSetOf()) { it.imageUrl }
        kept.filterNot { FILE_SCHEME + it.absolutePath in used }.forEach { it.delete() }
    }

    private fun recordIn(file: AtomicFile): UnsavedRecord? =
        runCatching { json.decodeFromString<UnsavedRecord>(file.readFully().toString(Charsets.UTF_8)) }.getOrNull()

    private fun fileFor(owner: String?, listId: String) = AtomicFile(File(directory, keyOf(owner, listId) + SUFFIX))

    private fun keyOf(owner: String?, listId: String): String =
        MessageDigest.getInstance("SHA-256").digest("$owner\u0000$listId".toByteArray()).joinToString("") { "%02x".format(it) }

    private companion object {
        const val SUFFIX = ".json"
        const val FILE_SCHEME = "file://"
    }
}

@Serializable
private data class UnsavedRecord(val version: Long, val cards: List<CardRecord>, val tiers: List<TierRecord>, val draftId: String = "") {
    fun toDomain() = UnsavedRanking(version, cards.map { it.toDomain() }, tiers.map { it.toDomain() }, draftId)

    companion object {
        fun of(ranking: UnsavedRanking, picture: (String) -> String?) = UnsavedRecord(
            ranking.version,
            ranking.cards.map { CardRecord.of(it, picture) },
            ranking.tiers.map { TierRecord.of(it, picture) },
            ranking.draftId,
        )
    }
}

@Serializable
private data class TierRecord(
    val id: Long,
    val label: String,
    val colorLight: String,
    val colorDark: String,
    val items: List<CardRecord>,
    val isPool: Boolean = false,
    val caption: String? = null,
    val uid: String = "",
) {
    fun toDomain() = Tier(id, label, colorLight, colorDark, items.map { it.toDomain() }, isPool, caption, uid)

    companion object {
        fun of(tier: Tier, picture: (String) -> String?) = TierRecord(
            tier.id, tier.label, tier.colorLight, tier.colorDark, tier.items.map { CardRecord.of(it, picture) }, tier.isPool, tier.caption, tier.uid,
        )
    }
}

@Serializable
private data class CardRecord(
    val id: Long,
    val title: String,
    val imageUrl: String? = null,
    val source: String = TierItemSource.MANUAL.name,
    val uid: String = "",
    val credit: String? = null,
    val attribution: PublishedAttributionDto? = null,
    val sourceIndex: Int? = null,
    val focus: CoverFocusDto? = null,
    val keepWebCopyOnSave: Boolean = false,
) {
    fun toDomain() = TierItem(
        id = id, title = title, imageUrl = imageUrl,
        source = TierItemSource.entries.firstOrNull { it.name == source } ?: TierItemSource.MANUAL,
        uid = uid, credit = credit, attribution = attribution?.toDomain(), sourceIndex = sourceIndex,
        focus = focus.toDomain(), keepWebCopyOnSave = keepWebCopyOnSave,
    )

    companion object {
        fun of(card: TierItem, picture: (String) -> String?) = CardRecord(
            card.id, card.title, card.imageUrl?.let(picture), card.source.name, card.uid, card.credit, card.attribution?.toDto(),
            card.sourceIndex, card.focus?.let { CoverFocusDto(it.x, it.y, it.zoom) }, card.keepWebCopyOnSave,
        )
    }
}
