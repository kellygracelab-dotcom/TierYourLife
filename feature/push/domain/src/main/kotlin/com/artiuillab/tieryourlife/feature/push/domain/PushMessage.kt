package com.artiuillab.tieryourlife.feature.push.domain

/**
 * A push as the server sends it: data only, every value a string
 * (CONTRACT.md, «Feed top, the admin's counter and pushes»). The app writes
 * what is shown in the phone's own language.
 */
sealed interface PushMessage {

    /** «Waiting for you», the owner's alone. [total] zero takes the notification down. */
    data class AdminSummary(
        val total: Int,
        val approval: Int,
        val updates: Int,
        val reports: Int,
        val proposals: Int,
    ) : PushMessage {
        /** Admin opens on the first queue with something in it, in the website's order. */
        val firstPane: String?
            get() = listOf("approval" to approval, "updates" to updates, "reports" to reports, "proposals" to proposals)
                .firstOrNull { it.second > 0 }?.first
    }

    /** The owner's words, to one person or to everyone: [personal] says which. */
    data class FromUs(
        val id: String,
        val title: String,
        val body: String,
        val opens: PushOpen,
        val personal: Boolean,
    ) : PushMessage

    /** A list somebody asked for by searching is made. Without the owner's words the app has its own. */
    data class SearchReady(
        val id: String,
        val listId: String,
        val listTitle: String,
        val title: String?,
        val body: String?,
    ) : PushMessage

    companion object {
        fun of(data: Map<String, String>): PushMessage? = when (data["type"]) {
            "admin-summary" -> AdminSummary(
                total = data.count("total") ?: return null,
                approval = data.count("approval") ?: 0,
                updates = data.count("updates") ?: 0,
                reports = data.count("reports") ?: 0,
                proposals = data.count("proposals") ?: 0,
            )

            "personal", "news" -> FromUs(
                id = data["id"].orEmpty(),
                title = data["title"]?.takeIf { it.isNotBlank() } ?: return null,
                body = data["body"].orEmpty(),
                opens = PushOpen.of(data["opens"], data["listId"]),
                personal = data["type"] == "personal",
            )

            "search-ready" -> SearchReady(
                id = data["id"].orEmpty(),
                listId = data["listId"]?.takeIf { it.isNotBlank() } ?: return null,
                listTitle = data["listTitle"].orEmpty(),
                title = data["title"]?.takeIf { it.isNotBlank() },
                body = data["body"]?.takeIf { it.isNotBlank() },
            )

            else -> null
        }

        private fun Map<String, String>.count(key: String): Int? = get(key)?.trim()?.toIntOrNull()?.coerceAtLeast(0)
    }
}
