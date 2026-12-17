package com.artiuillab.tieryourlife.feature.community.domain.model

/** Where a reader opened a list, for the server's figures (`GET /lists/{id}?from=`). */
enum class OpenedFrom(val wire: String) {
    New("new"),
    Featured("featured"),
    ;

    companion object {
        fun of(wire: String?): OpenedFrom? = entries.firstOrNull { it.wire == wire }
    }
}
