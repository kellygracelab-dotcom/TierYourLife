package com.artiuillab.tieryourlife.feature.tier.domain.model

/** In-process handoff from a result or photo to its card. Only cache keys are kept, never the pictures. */
object CardPicturePreviews {
    data class Key(val key: String, val extras: Map<String, String>)

    private const val LIMIT = 256
    private val recent = object : LinkedHashMap<String, Key>(LIMIT, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Key>?): Boolean = size > LIMIT
    }

    @Synchronized fun get(address: String): Key? = recent[address]

    @Synchronized fun put(address: String, key: String, extras: Map<String, String>) {
        recent[address] = Key(key, extras)
    }

    /** The picker URI or web address becomes an immutable private file before the board displays it. */
    @Synchronized fun copied(source: String, path: String) {
        recent[source]?.let { recent[path] = it }
    }
}
