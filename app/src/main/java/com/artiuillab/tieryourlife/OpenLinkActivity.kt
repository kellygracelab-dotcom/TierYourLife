package com.artiuillab.tieryourlife

import android.app.Activity
import android.os.Bundle
import com.artiuillab.tieryourlife.feature.push.data.launchIntent
import com.artiuillab.tieryourlife.feature.push.domain.PushOpen

/**
 * A list's address on the website, tapped anywhere on the phone. Never seen:
 * it hands the list to the app the way a tapped notification does. The app
 * would otherwise open a second time, inside the messenger the link was in.
 */
class OpenLinkActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        opensAt(intent.data?.pathSegments.orEmpty()).launchIntent(this)?.let(::startActivity)
        finish()
    }
}

/** `/l/{id}`; what follows the path (`?utm_…`, `?from=share`) is not looked at. No list there: Community. */
internal fun opensAt(path: List<String>): PushOpen {
    val (page, id) = path.filter { it.isNotEmpty() }.takeIf { it.size == 2 } ?: return PushOpen.Community
    return if (page == "l" && LIST_ID.matches(id)) PushOpen.PublishedList(id) else PushOpen.Community
}

// A link is anybody's text, and the id goes into the address the server is asked at.
private val LIST_ID = Regex("[A-Za-z0-9_-]{1,64}")
