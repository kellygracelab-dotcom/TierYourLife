package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import com.artiuillab.tieryourlife.feature.community.domain.model.ModerationReport
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportReason

internal val previewReports = listOf(
    ModerationReport(
        listId = "1",
        listTitle = "Every A24 film, ranked",
        authorName = "Olena Marchuk",
        reasons = listOf(ReportReason.Spam, ReportReason.Other),
        notes = listOf("Every card is a link to the same shop."),
        reportCount = 3,
        newestAtMillis = 0,
        hidden = true,
        reviewed = false,
    ),
    ModerationReport(
        listId = "2",
        listTitle = "Ramen places in Kyiv",
        authorName = "Someone Else",
        reasons = listOf(ReportReason.Hate),
        notes = emptyList(),
        reportCount = 1,
        newestAtMillis = 0,
        hidden = false,
        reviewed = true,
    ),
    ModerationReport(
        listId = "3",
        listTitle = "Best goalkeepers of the decade",
        authorName = "Taras",
        reasons = listOf(ReportReason.WrongCategory),
        notes = emptyList(),
        reportCount = 1,
        newestAtMillis = 0,
        hidden = false,
        reviewed = false,
    ),
)

private const val HOUR = 60 * 60 * 1000L

private fun shown(id: String, title: String, author: String, cards: Int, anonymous: Boolean = false) =
    com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary(
        id = id,
        title = title,
        authorUid = "",
        authorName = author,
        category = "other",
        itemCount = cards,
        updatedAtMillis = 0,
        anonymous = anonymous,
    )

/** Two Updates held for staff, sent hours before whenever the test runs, so «Sent» reads the same. */
internal fun previewUpdates(now: Long = System.currentTimeMillis()) = listOf(
    com.artiuillab.tieryourlife.feature.community.domain.model.HeldUpdate(
        id = "u1",
        revision = 3,
        submittedAt = now - 2 * HOUR,
        why = com.artiuillab.tieryourlife.feature.community.domain.model.HeldWhy(
            wordsSexual = 0.73,
            pictures = listOf(
                com.artiuillab.tieryourlife.feature.community.domain.model.EdgePicture(
                    name = "c4",
                    url = "https://tieryourlife.com/img/original/published/u1/c4",
                    adult = com.artiuillab.tieryourlife.feature.community.domain.model.Likelihood.Possible,
                    racy = com.artiuillab.tieryourlife.feature.community.domain.model.Likelihood.Likely,
                    violence = com.artiuillab.tieryourlife.feature.community.domain.model.Likelihood.VeryUnlikely,
                ),
            ),
        ),
        before = shown("u1", "Every A24 film, ranked", "Olena Marchuk", 24),
        after = shown("u1", "Every A24 film, ranked (2025 cut)", "Olena Marchuk", 27),
        publishedBy = null,
    ),
    com.artiuillab.tieryourlife.feature.community.domain.model.HeldUpdate(
        id = "u2",
        revision = 1,
        submittedAt = now - 5 * HOUR,
        why = com.artiuillab.tieryourlife.feature.community.domain.model.HeldWhy(wordsSexual = 0.61),
        before = shown("u2", "Ramen places in Kyiv", "", 9, anonymous = true),
        after = shown("u2", "Ramen places in Kyiv", "", 11, anonymous = true),
        publishedBy = "Taras",
    ),
)

/** Both versions of [update], with one text changed and one new. */
internal fun previewVersions(update: com.artiuillab.tieryourlife.feature.community.domain.model.HeldUpdate): com.artiuillab.tieryourlife.feature.community.domain.model.HeldVersions {
    val tier = com.artiuillab.tieryourlife.feature.tier.domain.model.Tier(1, "S", "#B03A32", "#F1948C", emptyList())
    fun card(id: Long, title: String) = com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem(id, title, "https://img.test/600x900/$id.jpg")
    fun list(summary: com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary) =
        com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList(summary, listOf(tier), listOf(card(0, "Hereditary"), card(1, "Moonlight")))
    return com.artiuillab.tieryourlife.feature.community.domain.model.HeldVersions(
        list(update.before), list(update.after),
        listOf(
            com.artiuillab.tieryourlife.feature.community.domain.model.StaffCardText(card(0, "Hereditary"), tier, "The quietest horror there is. I left the light on for a week.", was = "Scary."),
            com.artiuillab.tieryourlife.feature.community.domain.model.StaffCardText(card(1, "Moonlight"), null, "Three people, one life."),
        ),
    )
}
