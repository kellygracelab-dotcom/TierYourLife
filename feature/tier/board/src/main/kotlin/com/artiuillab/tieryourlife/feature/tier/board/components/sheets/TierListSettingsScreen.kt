package com.artiuillab.tieryourlife.feature.tier.board.components.sheets

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.BarredScreen
import com.artiuillab.tieryourlife.core.theme.layout.CenteredContent
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.core.theme.layout.atMost
import com.artiuillab.tieryourlife.core.theme.layout.topBarHeight
import com.artiuillab.tieryourlife.core.theme.layout.topBarTitleStyle
import com.artiuillab.tieryourlife.core.theme.preview.TierYourLifeDevicePreviews
import com.artiuillab.tieryourlife.core.theme.ui.BackIcon
import com.artiuillab.tieryourlife.core.theme.ui.ReturnToPoolDialog
import com.artiuillab.tieryourlife.core.theme.ui.SettingsGroup
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.community.domain.model.UpdateReview
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.components.note.Thoughts
import com.artiuillab.tieryourlife.feature.tier.board.components.previewTierList
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.Publishing
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListDisplayMode
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

@Composable
fun TierListSettingsScreenContent(
    list: TierList,
    onBack: () -> Unit,
    onAddTier: (label: String, caption: String?, colorLight: String, colorDark: String) -> Unit,
    onSetDisplayMode: (displayMode: TierListDisplayMode) -> Unit,
    signedIn: Boolean = false,
    publishing: Boolean = false,
    publishError: PublishError? = null,
    publicPending: Boolean? = null,
    categoryWanted: Boolean = false,
    onSetPublic: (Boolean) -> Unit = {},
    publishedIsBehind: Boolean = false,
    awaitingApproval: Boolean = false,
    updateReview: UpdateReview? = null,
    onUpdatePublished: () -> Unit = {},
    /** The bar's publish, so both places say and do the same; null falls back to [onSetPublic] and [onUpdatePublished]. */
    onPublish: ((Publishing) -> Unit)? = null,
    onSetCategory: (String) -> Unit = {},
    onCategoryNotChosen: () -> Unit = {},
    /** Opens the proposal form, filing lists under the board's own section meanwhile; null where there is none. */
    onProposeSection: ((String?) -> Unit)? = null,
    onChooseCover: () -> Unit = {},
    onAdjustCover: () -> Unit = {},
    onChooseTopic: () -> Unit = {},
    onAddCards: () -> Unit = {},
    /** The bar's Share, of the published list; null while it is not out. */
    onShareLink: (() -> Unit)? = null,
    /** The published list's own page, where readers' rankings and its link are; null while it is not out. */
    onSeeInCommunity: (() -> Unit)? = null,
    /** The Community list a copy was made from; there whether or not the link under the title was hidden. */
    onOpenOriginal: (() -> Unit)? = null,
    onReturnAllToPool: (() -> Unit)? = null,
    /** Into the trash after asking; null where there is no deleting from here. */
    onDeleteList: (() -> Unit)? = null,
    /** Some card of some list has words of the person's own: its corner has a switch then. */
    hasWords: Boolean = false,
    /** Who reads the words on this list's cards; its switch is there once the list is out and has any. */
    thoughts: Thoughts? = null,
) {
    var deleteVisible by rememberSaveable { mutableStateOf(false) }
    var tierEditorVisible by rememberSaveable { mutableStateOf(false) }
    var returnToPoolVisible by rememberSaveable { mutableStateOf(false) }
    var categorySheetVisible by rememberSaveable { mutableStateOf(false) }
    val rankedTierCount = list.tiers.count { !it.isPool }
    val published = publicPending ?: list.isPublic

    Column(Modifier.fillMaxSize().testTag(TierDetailTestTags.LIST_SETTINGS_SCREEN)) {
        BarredScreen(
            bar = {
                ListSettingsTopBar(onBack = onBack)
            },
        ) {
            Column(Modifier.fillMaxSize()) {
                // One scrolling column, kept clear of the navigation bar at the
                // bottom and of the system bars at the sides when sideways, so
                // the last row is never under them.
                CenteredContent(
                    ContentWidth.Reading,
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)))
                        .padding(bottom = 16.dp),
                ) {
                    // What others see of the list, the list itself, how it is shown, and last,
                    // in the warning colour, what cannot be taken back lightly.
                    PublicationGroup(
                        list = list,
                        published = published,
                        signedIn = signedIn,
                        publishing = publishing,
                        publishError = publishError,
                        publishedIsBehind = publishedIsBehind,
                        awaitingApproval = awaitingApproval,
                        updateReview = updateReview,
                        publicPending = publicPending,
                        onPublish = onPublish,
                        onSetPublic = onSetPublic,
                        onUpdatePublished = onUpdatePublished,
                        onAddCards = onAddCards,
                        onSeeInCommunity = onSeeInCommunity,
                        onShareLink = onShareLink,
                        onOpenOriginal = onOpenOriginal,
                        onChooseCategory = { categorySheetVisible = true },
                        onChooseTopic = onChooseTopic,
                        onChooseCover = onChooseCover,
                        onAdjustCover = onAdjustCover,
                        thoughts = thoughts,
                    )

                    SettingsGroup(stringResource(R.string.list_settings_group_list)) {
                        NewTierRow(
                            tierCount = rankedTierCount,
                            hasRoom = list.hasRoomForATier,
                            onClick = { tierEditorVisible = true },
                        )
                    }
                    DisplayGroup(selected = list.displayMode, hasWords = hasWords, onSelect = onSetDisplayMode)

                    CarefulGroup(
                        onReturnAllToPool = onReturnAllToPool?.let { { returnToPoolVisible = true } },
                        hasPlacedCards = list.tiers.any { !it.isPool && it.items.isNotEmpty() },
                        // Down while it is going down already: nothing to offer.
                        onTakeDown = { onSetPublic(false) }.takeIf { published && publicPending != false },
                        takeDownEnabled = !publishing,
                        onDelete = onDeleteList?.let { { deleteVisible = true } },
                    )
                }
            }
        }
    }

    if (returnToPoolVisible) {
        ReturnToPoolDialog(
            onDismiss = { returnToPoolVisible = false },
            onConfirm = {
                returnToPoolVisible = false
                onReturnAllToPool?.invoke()
            },
        )
    }

    if (deleteVisible && onDeleteList != null) {
        DeleteListDialog(
            title = list.title,
            published = published,
            onDismiss = { deleteVisible = false },
            onConfirm = {
                deleteVisible = false
                onDeleteList()
            },
        )
    }

    if (categorySheetVisible || categoryWanted) {
        CategorySheet(
            selected = list.category,
            onDismiss = {
                categorySheetVisible = false
                onCategoryNotChosen()
            },
            onSelect = {
                onSetCategory(it)
                categorySheetVisible = false
            },
            withWaiting = true,
            onPropose = onProposeSection?.let { propose ->
                {
                    categorySheetVisible = false
                    onCategoryNotChosen()
                    propose(list.category)
                }
            },
        )
    }

    if (tierEditorVisible) {
        TierEditorSheet(
            onDismiss = { tierEditorVisible = false },
            onSave = { label, caption, colorLight, colorDark ->
                onAddTier(label, caption, colorLight, colorDark)
                tierEditorVisible = false
            },
        )
    }
}

@Composable
private fun ListSettingsTopBar(onBack: () -> Unit) {
    val backDescription = stringResource(ThemeR.string.tier_detail_content_description_back)
    Box(
        modifier = Modifier
            .fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Row(
            modifier = Modifier
                .atMost(ContentWidth.Reading)
                .height(topBarHeight())
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = backDescription },
            ) { BackIcon() }
            Text(
                text = stringResource(R.string.tier_list_settings_title),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
                style = topBarTitleStyle(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@TierYourLifeDevicePreviews
@Composable
private fun TierListSettingsScreenLightPreview() = TierYourLifeTheme(false) {
    TierListSettingsScreenContent(
        list = previewTierList,
        onBack = {},
        onAddTier = { _, _, _, _ -> },
        onSetDisplayMode = {},
    )
}

@TierYourLifeDevicePreviews
@Composable
private fun TierListSettingsScreenDarkPreview() = TierYourLifeTheme(true) {
    TierListSettingsScreenContent(
        list = previewTierList,
        onBack = {},
        onAddTier = { _, _, _, _ -> },
        onSetDisplayMode = {},
    )
}
