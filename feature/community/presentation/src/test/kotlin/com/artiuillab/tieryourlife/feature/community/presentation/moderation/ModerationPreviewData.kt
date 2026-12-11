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
