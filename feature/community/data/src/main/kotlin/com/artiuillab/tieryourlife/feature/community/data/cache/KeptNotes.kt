package com.artiuillab.tieryourlife.feature.community.data.cache

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.feature.community.domain.model.ListNotes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * What the server last said of the words on this account's published lists, a row beside the feeds for each. Only a
 * copy: a row gone is asked for again. Each belongs to the account that read it.
 */
@Singleton
class KeptNotes @Inject constructor(private val dao: FeedCacheDao) {

    private val known = MutableStateFlow(emptyMap<String, ListNotes?>())

    fun of(owner: String?, listId: String): Flow<ListNotes?> {
        val key = keyOf(owner ?: return MutableStateFlow(null), listId)
        return known.map { it[key] }.onStart { load(key) }.distinctUntilChanged()
    }

    suspend fun now(owner: String, listId: String): ListNotes? = keyOf(owner, listId).let { key ->
        load(key)
        known.value[key]
    }

    suspend fun keep(owner: String, listId: String, notes: ListNotes) {
        val key = keyOf(owner, listId)
        known.update { it + (key to notes) }
        quietly { System.currentTimeMillis().let { now -> dao.put(FeedCacheEntity(key, json.encodeToString(Row.serializer(), notes.toRow()), now, now)) } }
    }

    suspend fun forget(owner: String, listId: String) {
        val key = keyOf(owner, listId)
        known.update { it + (key to null) }
        quietly { dao.drop(key) }
    }

    private suspend fun load(key: String) {
        if (key in known.value) return
        val row = quietly { dao.get(key) }?.let { quietly { json.decodeFromString(Row.serializer(), it.json).toNotes() } }
        // Something said meanwhile is newer than the row.
        known.update { if (key in it) it else it + (key to row) }
        if (row != null) quietly { dao.touch(key, System.currentTimeMillis()) }
    }

    /** By its kind alone: a message may quote the words. */
    private inline fun <T> quietly(block: () -> T): T? =
        runSuspendCatching(block).onFailure { Timber.w("Keeping what is shown of a list's words failed: ${it.javaClass.simpleName}") }.getOrNull()

    private fun keyOf(owner: String, listId: String) = "notes:$owner:$listId"

    @Serializable
    private class Row(
        val version: Long,
        val show: Boolean? = null,
        val hidden: Set<String> = emptySet(),
        val out: Map<String, String> = emptyMap(),
        val waiting: Map<String, String>? = null,
    )

    private fun ListNotes.toRow() = Row(version, show, hidden, out, waiting)

    private fun Row.toNotes() = ListNotes(version, show, hidden, out, waiting)

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}
