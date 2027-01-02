package com.artiuillab.tieryourlife.feature.tier.board.components.sheets

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.color.TierYourLifeMedia
import com.artiuillab.tieryourlife.core.theme.layout.BarredScreen
import com.artiuillab.tieryourlife.core.theme.layout.CenteredContent
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.core.theme.layout.LocalBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.layout.atMost
import com.artiuillab.tieryourlife.core.theme.layout.topBarHeight
import com.artiuillab.tieryourlife.core.theme.layout.topBarTitleStyle
import com.artiuillab.tieryourlife.core.theme.preview.TierYourLifeDevicePreviews
import com.artiuillab.tieryourlife.core.theme.type.TierYourLifeType
import com.artiuillab.tieryourlife.core.theme.ui.BackIcon
import com.artiuillab.tieryourlife.core.theme.ui.FormatListNumberedIcon
import com.artiuillab.tieryourlife.core.theme.ui.GridViewIcon
import com.artiuillab.tieryourlife.core.theme.ui.ReturnToPoolDialog
import com.artiuillab.tieryourlife.core.theme.ui.ViewCarouselIcon
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.community.domain.model.UpdateReview
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.components.previewTierList
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.Publishing
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListDisplayMode
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

private val DisplayModeSelectedTintLight = Color(0xFFEDEBFA)
private val DisplayModeSelectedTintDark = Color(0xFF2E2F45)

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
                    // Three groups: what others see of the list, the list itself, and
                    // last, apart and in the warning colour, what cannot be taken back lightly.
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
                    )

                    GroupLabel(stringResource(R.string.list_settings_group_list))
                    NewTierRow(
                        tierCount = rankedTierCount,
                        hasRoom = list.hasRoomForATier,
                        onClick = { tierEditorVisible = true },
                    )
                    DisplayModeSection(selected = list.displayMode, hasWords = hasWords, onSelect = onSetDisplayMode)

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

@Composable
private fun DisplayModeSection(
    selected: TierListDisplayMode,
    hasWords: Boolean,
    onSelect: (TierListDisplayMode) -> Unit,
) {
    Column {
        Text(
            text = stringResource(R.string.tier_list_settings_display_section),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 2.dp),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.tier_list_settings_display_section_caption),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            style = TierYourLifeType.current.supportingLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.selectableGroup()) {
            DisplayModeRow(
                selected = selected == TierListDisplayMode.WRAP,
                icon = { size, color -> GridViewIcon(size, color) },
                title = stringResource(R.string.tier_list_settings_mode_wrapped),
                subtitle = stringResource(R.string.tier_list_settings_mode_wrapped_sub),
                onClick = { onSelect(TierListDisplayMode.WRAP) },
                testTag = TierDetailTestTags.LIST_SETTINGS_MODE_WRAP,
            )
            DisplayModeRow(
                selected = selected == TierListDisplayMode.HORIZONTAL_SCROLL,
                icon = { size, color -> ViewCarouselIcon(size, color) },
                title = stringResource(R.string.tier_list_settings_mode_strip),
                subtitle = stringResource(R.string.tier_list_settings_mode_strip_sub),
                onClick = { onSelect(TierListDisplayMode.HORIZONTAL_SCROLL) },
                testTag = TierDetailTestTags.LIST_SETTINGS_MODE_STRIP,
            )
            DisplayModeRow(
                selected = selected == TierListDisplayMode.FLAT_RANKED,
                icon = { size, color -> FormatListNumberedIcon(size, color) },
                title = stringResource(R.string.tier_list_settings_mode_ranked),
                subtitle = stringResource(R.string.tier_list_settings_mode_ranked_sub),
                onClick = { onSelect(TierListDisplayMode.FLAT_RANKED) },
                testTag = TierDetailTestTags.LIST_SETTINGS_MODE_RANKED,
            )
        }
        val memory = LocalBoardLayoutMemory.current
        // Under the three ways to show the tiers: both are for every list.
        CardsSwitchRow(R.string.board_names_on_cards, R.string.board_names_on_cards_sub, memory.namesOnCards, TierDetailTestTags.NAMES_ON_CARDS) {
            memory.namesOnCards = it
        }
        if (hasWords) {
            CardsSwitchRow(R.string.board_corner_on_cards, R.string.board_corner_on_cards_sub, memory.cornerOnCards, TierDetailTestTags.CORNER_ON_CARDS) {
                memory.cornerOnCards = it
            }
        }
    }
}

@Composable
private fun CardsSwitchRow(@StringRes title: Int, @StringRes about: Int, on: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .testTag(tag)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(text = stringResource(title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                text = stringResource(about),
                style = TierYourLifeType.current.supportingLabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = on, onCheckedChange = null)
    }
}

@Composable
private fun DisplayModeRow(
    selected: Boolean,
    icon: @Composable (Dp, Color) -> Unit,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    val isDark = TierYourLifeMedia.current.isDark
    val background = if (selected) {
        if (isDark) DisplayModeSelectedTintDark else DisplayModeSelectedTintLight
    } else {
        Color.Transparent
    }
    val accent = MaterialTheme.colorScheme.primary
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(background)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .testTag(testTag)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.Top,
    ) {
        RadioDot(
            selected = selected,
            color = if (selected) accent else MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(top = 2.dp),
        )
        icon(24.dp, if (selected) accent else neutral)
        Column(Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(text = subtitle, style = TierYourLifeType.current.supportingLabel, color = neutral)
        }
    }
}

@Composable
private fun RadioDot(selected: Boolean, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(20.dp)) {
        val strokeWidth = 2.dp.toPx()
        drawCircle(color, radius = (20.dp.toPx() - strokeWidth) / 2f, style = Stroke(strokeWidth))
        if (selected) {
            drawCircle(color, radius = 5.dp.toPx())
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
