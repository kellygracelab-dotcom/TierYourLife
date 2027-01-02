@file:OptIn(ExperimentalMaterial3Api::class)

package com.artiuillab.tieryourlife.feature.tier.board

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.currentWindowShape
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.core.theme.preview.TierYourLifeDevicePreviews
import com.artiuillab.tieryourlife.core.theme.ui.text
import com.artiuillab.tieryourlife.feature.tier.board.components.BoardIndex
import com.artiuillab.tieryourlife.feature.tier.board.components.note.CardPageLayer
import com.artiuillab.tieryourlife.feature.tier.board.components.note.CardScreens
import com.artiuillab.tieryourlife.feature.tier.board.components.note.ReaderPageLayer
import com.artiuillab.tieryourlife.feature.tier.board.components.note.rememberCardScreens
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.LargePictures
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.LocalLargePictures
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.rememberLargePictures
import com.artiuillab.tieryourlife.feature.tier.board.components.previewTierList
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.ProvideTextCardFitters
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.ReaderHeaderActions
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.SubtitleLink
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.TierScreenTopBar
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.WideReaderHeader
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListSummary
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

private const val LOADING_SPINNER_DELAY_MILLIS = 150L

@Composable
fun TierDetailScreenContent(
    allLists: List<TierListSummary> = emptyList(),
    onOpenList: (Long) -> Unit = {},
    /** Asked once the window has room for the column of boards beside this one: [allLists] is read for it only then. */
    onBoardsBesideWanted: () -> Unit = {},
    state: TierDetailUiState,
    actions: TierDetailActions = TierDetailActions(),
    addedItemIds: List<Long> = emptyList(),
    userMessages: Flow<UserMessage> = emptyFlow(),
    readOnly: Boolean = false,
    subtitle: String? = null,
    /** Tapped at the end of [subtitle]: how many others ranked the list, which opens their rankings. */
    subtitleLink: SubtitleLink? = null,
    onReaderMoreClick: (() -> Unit)? = null,
    readerAuthor: (@Composable () -> Unit)? = null,
    belowTopBar: (@Composable () -> Unit)? = null,
    poolAccessories: (@Composable (folded: Boolean) -> Unit)? = null,
    /**
     * The same controls as [poolAccessories], for the bar when the pool sits
     * beside the rows or docks under them on a tablet; [BoardBar.Compact] is a
     * short window's single bar, which then also has to say what [belowTopBar]
     * would have said.
     */
    barExtras: (@Composable RowScope.(BoardBar) -> Unit)? = null,
    /** A line under the side or docked pool's title, where [poolAccessories]' sentence goes then; told which bar is above. */
    poolNote: (@Composable (BoardBar) -> Unit)? = null,
    /** On a tablet held upright, the line under the title that takes [belowTopBar]'s place: who made it, in which section. */
    titleSubline: (@Composable () -> Unit)? = null,
    /** Someone else's list on a tablet or an open fold: its header in one line. */
    wideReader: WideReaderHeader? = null,
    /** On a phone held upright, a reader's Share action beside the title and private copy action beside Play. */
    readerActions: ReaderHeaderActions? = null,
    /** Under the last row, scrolling with them. */
    footer: (@Composable () -> Unit)? = null,
    /** The first cards' pictures, known before the list's own cards are: fetched at their tiles' size meanwhile. */
    picturesAhead: List<String> = emptyList(),
) {
    // Beside the board once there is room. Held back on a short window too: a
    // phone in landscape is wide enough for the column and too short for the board.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val roomForIndex = !readOnly &&
            currentWindowShape.holdsTwoPanes &&
            maxHeight >= INDEX_NEEDS_HEIGHT
        val wantBoardsBeside by rememberUpdatedState(onBoardsBesideWanted)
        LaunchedEffect(roomForIndex) { if (roomForIndex) wantBoardsBeside() }
        val showsIndex = roomForIndex && allLists.size > 1
        val cardScreens = rememberCardScreens()
        val largePictures = rememberLargePictures()
        val list = (state as? TierDetailUiState.Success)?.list
        val pageOpen = list != null && (actions.words != null || actions.readerThoughts != null) && cardScreens.page.value != null

        // Under a card's page the board keeps its place, and a screen reader does not go there.
        Row(Modifier.fillMaxSize().then(if (pageOpen) Modifier.clearAndSetSemantics {} else Modifier)) {
            if (showsIndex) {
                BoardIndex(
                    lists = allLists,
                    selectedId = (state as? TierDetailUiState.Success)?.list?.id ?: -1L,
                    onSelect = onOpenList,
                )
            }
            // One set of measured names for the whole board, kept as rows leave and come back (Codex AD30).
            ProvideTextCardFitters {
                TierDetailPane(
                    state = state,
                    actions = actions,
                    addedItemIds = addedItemIds,
                    userMessages = userMessages,
                    readOnly = readOnly,
                    subtitle = subtitle,
                    subtitleLink = subtitleLink,
                    onReaderMoreClick = onReaderMoreClick,
                    readerAuthor = readerAuthor,
                    belowTopBar = belowTopBar,
                    poolAccessories = poolAccessories,
                    barExtras = barExtras,
                    poolNote = poolNote,
                    titleSubline = titleSubline,
                    wideReader = wideReader,
                    readerActions = readerActions,
                    footer = footer,
                    indexBeside = showsIndex,
                    picturesAhead = picturesAhead,
                    cardScreens = cardScreens,
                    largePictures = largePictures,
                )
            }
        }
        if (list != null) {
            CompositionLocalProvider(LocalLargePictures provides largePictures) {
                when {
                    actions.words != null -> CardPageLayer(list, actions.words, cardScreens, actions.thoughts)
                    actions.readerThoughts != null -> ReaderPageLayer(list, actions.readerThoughts, cardScreens)
                }
            }
        }
    }
}

/** A phone turned sideways clears the width and has 360dp of height left, which is a board nobody can rank in. */
private val INDEX_NEEDS_HEIGHT = 480.dp

@Composable
private fun TierDetailPane(
    state: TierDetailUiState,
    actions: TierDetailActions,
    addedItemIds: List<Long>,
    userMessages: Flow<UserMessage>,
    readOnly: Boolean,
    subtitle: String?,
    subtitleLink: SubtitleLink?,
    onReaderMoreClick: (() -> Unit)?,
    readerAuthor: (@Composable () -> Unit)?,
    belowTopBar: (@Composable () -> Unit)?,
    poolAccessories: (@Composable (folded: Boolean) -> Unit)?,
    barExtras: (@Composable RowScope.(BoardBar) -> Unit)?,
    poolNote: (@Composable (BoardBar) -> Unit)?,
    titleSubline: (@Composable () -> Unit)?,
    wideReader: WideReaderHeader?,
    readerActions: ReaderHeaderActions?,
    footer: (@Composable () -> Unit)?,
    indexBeside: Boolean,
    picturesAhead: List<String>,
    cardScreens: CardScreens,
    largePictures: LargePictures,
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        when (state) {
            is TierDetailUiState.Loading -> {
                var spinnerVisible by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    delay(LOADING_SPINNER_DELAY_MILLIS)
                    spinnerVisible = true
                }

                // No top bar with an empty title: on a list just created it
                // appeared, then filled in, which is the flicker.
                Box(
                    Modifier
                        .fillMaxSize()
                        .testTag(TierDetailTestTags.LOADING),
                    contentAlignment = Alignment.Center,
                ) {
                    if (spinnerVisible) {
                        CircularProgressIndicator()
                    }
                }
            }

            is TierDetailUiState.Success -> BoardTips(state.list, actions, readOnly) { heard ->
                TierScreenBody(
                    list = state.list,
                    savedPoolEmpty = state.savedPoolEmpty,
                    actions = heard,
                    addedItemIds = addedItemIds,
                    userMessages = userMessages,
                    readOnly = readOnly,
                    subtitle = subtitle,
                    subtitleLink = subtitleLink,
                    onReaderMoreClick = onReaderMoreClick,
                    readerAuthor = readerAuthor,
                    belowTopBar = belowTopBar,
                    poolAccessories = poolAccessories,
                    barExtras = barExtras,
                    poolNote = poolNote,
                    titleSubline = titleSubline,
                    wideReader = wideReader,
                    readerActions = readerActions,
                    footer = footer,
                    indexBeside = indexBeside,
                    picturesAhead = picturesAhead,
                    cardScreens = cardScreens,
                    largePictures = largePictures,
                )
            }

            TierDetailUiState.NotFound -> {
                Column {
                    TierScreenTopBar(title = "", onBack = actions.onBack)
                    Text(
                        text = stringResource(R.string.tier_detail_not_found),
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            TierDetailUiState.ReadFailed -> {
                Column {
                    TierScreenTopBar(title = "", onBack = actions.onBack)
                    Text(
                        text = stringResource(ThemeR.string.list_read_failed),
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    OutlinedButton(
                        onClick = actions.onRetryRead,
                        modifier = Modifier.padding(horizontal = 16.dp).testTag(TierDetailTestTags.RETRY_READ),
                    ) { Text(stringResource(ThemeR.string.action_try_again)) }
                }
            }
        }
    }
}

@TierYourLifeDevicePreviews
@Composable
private fun TierScreenLightPreview() = TierYourLifeTheme(false) {
    TierDetailScreenContent(state = TierDetailUiState.Success(previewTierList))
}

@TierYourLifeDevicePreviews
@Composable
private fun TierScreenDarkPreview() = TierYourLifeTheme(true) {
    TierDetailScreenContent(state = TierDetailUiState.Success(previewTierList))
}

@Preview(name = "Loading", device = "id:pixel_9", showBackground = true, showSystemUi = true)
@Composable
fun TierScreenLoadingPreview() {
    TierYourLifeTheme {
        TierDetailScreenContent(state = TierDetailUiState.Loading)
    }
}

@Preview(name = "Error", device = "id:pixel_9", showBackground = true, showSystemUi = true)
@Composable
fun TierScreenErrorPreview() {
    TierYourLifeTheme {
        TierDetailScreenContent(
            state = TierDetailUiState.NotFound,
        )
    }
}
