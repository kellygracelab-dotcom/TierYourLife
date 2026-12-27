package com.artiuillab.tieryourlife.feature.community.data.cache

import android.content.Context
import android.util.AtomicFile
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.SharedCardDto
import com.artiuillab.tieryourlife.feature.community.domain.model.PlacingVersion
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

/** A link made here: whose ([owner] is null for a guest) and to which list. A guest's [claimToken] is all that proves it theirs. */
@Serializable
data class KeptRankingLink(
    val listId: String,
    val owner: String?,
    val code: String,
    val claimToken: String? = null,
    /** What the link says, whole: the same again needs no request. */
    val said: String? = null,
    /** One's own cards as they went with the last press, and which keeping of them the link shows. */
    val own: KeptOwnCards? = null,
    /** Changed here since, and that has not reached the link yet. */
    val unsent: Boolean = false,
    /** What it was last shared from: a copy's uid, or a draft's after [DRAFT]. Null in a link made before this was kept. */
    val from: String? = null,
) {
    val version: PlacingVersion? get() = when {
        from == null -> null
        from.startsWith(DRAFT) -> PlacingVersion.Draft(from.removePrefix(DRAFT))
        else -> PlacingVersion.Copy(from)
    }

    /** One that does not know what it was shared from is the copy's, and the draft's only where there is no copy. */
    fun follows(changed: PlacingVersion): Boolean = when {
        from != null -> from == changed.kept()
        changed is PlacingVersion.Draft -> !changed.besideCopy
        else -> true
    }

    fun sharedFrom(now: PlacingVersion): KeptRankingLink = copy(from = now.kept())
}

private const val DRAFT = "draft:"

private fun PlacingVersion.kept(): String = when (this) {
    is PlacingVersion.Copy -> uid
    is PlacingVersion.Draft -> DRAFT + id
}

/**
 * [names] are those cards' names on the board they were saved to since, by their keys in the link. [elsewhere]: another
 * device kept them, so of all it kept only the keys are known here and the next press keeps this board's anew.
 */
@Serializable
data class KeptOwnCards(
    val revision: Long,
    val cards: List<SharedCardDto>,
    val names: Map<String, String> = emptyMap(),
    val elsewhere: Boolean = false,
)

/** The links this device made, so that sharing again changes the same one. */
@Singleton
class KeptRankingLinks internal constructor(file: File) {

    @Inject
    constructor(@ApplicationContext context: Context) : this(File(context.filesDir, "ranking-links.json"))

    private val file = AtomicFile(file)
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Mutex()

    suspend fun read(listId: String, owner: String?): KeptRankingLink? =
        locked { all().firstOrNull { it.listId == listId && it.owner == owner } }

    /** Whether [code] was made here by [owner], or before anybody signed in and not claimed since. */
    suspend fun holds(code: String, owner: String?): Boolean =
        locked { all().any { it.code == code && (it.owner == owner || (it.owner == null && it.claimToken != null)) } }

    /** In place of the one this person had to the list. */
    suspend fun keep(link: KeptRankingLink) = locked { write(all().without(link.listId, link.owner) + link) }

    suspend fun forget(link: KeptRankingLink) = locked { write(all().without(link.listId, link.owner)) }

    private fun List<KeptRankingLink>.without(listId: String, owner: String?) = filterNot { it.listId == listId && it.owner == owner }

    private suspend fun <T> locked(action: () -> T): T = lock.withLock { withContext(Dispatchers.IO) { action() } }

    private fun all(): List<KeptRankingLink> =
        runCatching { json.decodeFromString<List<KeptRankingLink>>(file.readFully().toString(Charsets.UTF_8)) }.getOrDefault(emptyList())

    private fun write(links: List<KeptRankingLink>) {
        try {
            val stream = file.startWrite()
            try {
                stream.write(json.encodeToString(links).toByteArray())
                file.finishWrite(stream)
            } catch (error: IOException) {
                file.failWrite(stream)
                throw error
            }
        } catch (error: IOException) {
            // The link works all the same; sharing again makes another.
            Timber.w(error, "Keeping a ranking's link failed")
        }
    }
}
