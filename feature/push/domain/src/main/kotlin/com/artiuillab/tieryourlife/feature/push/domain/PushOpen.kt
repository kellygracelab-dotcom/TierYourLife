package com.artiuillab.tieryourlife.feature.push.domain

/** Where tapping a notification takes the app. */
sealed interface PushOpen {
    data object Home : PushOpen
    data object Community : PushOpen
    data class PublishedList(val id: String) : PushOpen

    /** A link to somebody's placing of a list; only an address on the website asks for it. */
    data class SharedRanking(val code: String) : PushOpen

    /** [pane] as the server names queues: approval, updates, reports, proposals; null for the list of panes. */
    data class Admin(val pane: String? = null) : PushOpen

    /** As an intent's extras, so it survives the trip through the system and back. */
    fun toExtras(): Map<String, String> = when (this) {
        Home -> mapOf(OPEN to "home")
        Community -> mapOf(OPEN to "community")
        is PublishedList -> mapOf(OPEN to "list", LIST to id)
        is SharedRanking -> mapOf(OPEN to RANKING, CODE to code)
        is Admin -> mapOf(OPEN to "admin") + (pane?.let { mapOf(PANE to it) } ?: emptyMap())
    }

    companion object {
        const val OPEN = "tyl.open"
        const val LIST = "tyl.list"
        const val PANE = "tyl.pane"
        const val CODE = "tyl.code"
        private const val RANKING = "ranking"

        /** What the server wrote in `opens`; a list without its id, or anything unknown, opens home. */
        fun of(opens: String?, listId: String?, pane: String? = null): PushOpen = when (opens) {
            "community" -> Community
            "list" -> listId?.takeIf { it.isNotBlank() }?.let(::PublishedList) ?: Home
            "admin" -> Admin(pane)
            else -> Home
        }

        /** Null when the intent did not come from a notification. */
        fun fromExtras(read: (String) -> String?): PushOpen? = read(OPEN)?.let { opens ->
            read(CODE)?.takeIf { opens == RANKING }?.let(::SharedRanking) ?: of(opens, read(LIST), read(PANE))
        }
    }
}
