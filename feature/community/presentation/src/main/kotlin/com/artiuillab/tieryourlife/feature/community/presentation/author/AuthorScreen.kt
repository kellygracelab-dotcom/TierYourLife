package com.artiuillab.tieryourlife.feature.community.presentation.author

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.BarredScreen
import com.artiuillab.tieryourlife.core.theme.layout.CenteredContent
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.core.theme.layout.atMost
import com.artiuillab.tieryourlife.core.theme.layout.topBarHeight
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.core.theme.ui.ActionFailedSnackbar
import com.artiuillab.tieryourlife.core.theme.ui.BackIcon
import com.artiuillab.tieryourlife.core.theme.ui.MoreIcon
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportReason
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.community.presentation.author.components.AuthorActionsSheet
import com.artiuillab.tieryourlife.feature.community.presentation.components.AuthorFace
import com.artiuillab.tieryourlife.feature.community.presentation.components.CommunityFeedList
import com.artiuillab.tieryourlife.feature.community.presentation.components.ListActionsSheet
import com.artiuillab.tieryourlife.feature.community.presentation.components.OnFiled
import com.artiuillab.tieryourlife.feature.community.presentation.components.ReportDialog
import com.artiuillab.tieryourlife.feature.community.presentation.components.ReportReceipt
import com.artiuillab.tieryourlife.feature.community.presentation.components.ReportSentDialog
import com.artiuillab.tieryourlife.feature.community.presentation.components.file
import com.artiuillab.tieryourlife.feature.community.presentation.components.shownName
import com.artiuillab.tieryourlife.feature.community.presentation.components.shownTitle
import com.artiuillab.tieryourlife.feature.community.presentation.feed.CommunityFeed
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowRefusal
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowRefusalSnackbar
import com.artiuillab.tieryourlife.feature.community.presentation.follow.SignInToFollow
import com.artiuillab.tieryourlife.feature.community.presentation.navigation.CommunityRoute
import com.artiuillab.tieryourlife.feature.tier.board.common.currentLanguageTag
import com.artiuillab.tieryourlife.feature.tier.domain.model.ListCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

private val PORTRAIT_SIZE = 80.dp

@Composable
fun AuthorScreen(
    onBack: () -> Unit,
    onOpenList: (CommunityRoute.CommunityList) -> Unit,
    onSignIn: () -> Unit = {},
    viewModel: AuthorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val hidden by viewModel.hidden.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshHidden()
        onPauseOrDispose {}
    }
    SignInToFollow(viewModel.signInRequests, onSignIn)
    val moderatorAction by viewModel.moderatorAction.collectAsStateWithLifecycle()
    AuthorScreenContent(
        state = state,
        moderatorAction = moderatorAction,
        hidden = hidden,
        onShowAuthorAgain = viewModel::showAuthorAgain,
        onToggleModerator = viewModel::toggleModerator,
        onBack = onBack,
        onOpenList = onOpenList,
        onRetry = viewModel::load,
        onHideList = viewModel::hideList,
        onHideAuthor = {
            viewModel.hideAuthor()
            onBack()
        },
        onReport = viewModel::report,
        onReportAuthor = viewModel::reportAuthor,
        onToggleFollow = viewModel::toggleFollow,
        userMessages = viewModel.userMessages,
        followRefusals = viewModel.followRefusals,
    )
}

@Composable
fun AuthorScreenContent(
    state: AuthorUiState,
    onBack: () -> Unit,
    onOpenList: (CommunityRoute.CommunityList) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onHideList: (id: String, title: String) -> Unit = { _, _ -> },
    onHideAuthor: () -> Unit = {},
    hidden: Boolean = false,
    onShowAuthorAgain: () -> Unit = {},
    onReport: (id: String, title: String, ReportReason, String?, OnFiled) -> Unit = { _, _, _, _, _ -> },
    onReportAuthor: (ReportReason, String?, OnFiled) -> Unit = { _, _, _ -> },
    onToggleFollow: () -> Unit = {},
    moderatorAction: ModeratorAction? = null,
    onToggleModerator: () -> Unit = {},
    userMessages: Flow<UserMessage> = emptyFlow(),
    followRefusals: Flow<FollowRefusal> = emptyFlow(),
) {
    var authorActionsVisible by remember { mutableStateOf(false) }
    val languageTag = currentLanguageTag()
    var actionsFor by remember { mutableStateOf<PublishedListSummary?>(null) }
    var reportFor by remember { mutableStateOf<PublishedListSummary?>(null) }
    val receipt = remember { mutableStateOf<ReportReceipt<PublishedListSummary>?>(null) }
    var reportingAuthor by remember { mutableStateOf(false) }
    val authorReceipt = remember { mutableStateOf<ReportReceipt<String>?>(null) }

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize().testTag(AuthorTestTags.SCREEN)) {
            BarredScreen(
                bar = {
                    AuthorTopBar(
                        onBack = onBack,
                        onMoreClick = if (state is AuthorUiState.Ready) {
                            { authorActionsVisible = true }
                        } else {
                            null
                        },
                    )
                },
            ) {
                Column(Modifier.fillMaxSize()) {
                    when (state) {
                        AuthorUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }

                        AuthorUiState.Failed -> Message(
                            title = stringResource(R.string.author_failed),
                            body = stringResource(R.string.home_community_failed_body),
                            action = stringResource(ThemeR.string.action_try_again),
                            onAction = onRetry,
                        )

                        AuthorUiState.Unavailable -> Message(
                            title = stringResource(R.string.author_unavailable),
                            body = stringResource(R.string.author_unavailable_body),
                            action = null,
                            onAction = {},
                        )

                        is AuthorUiState.Ready -> CenteredContent(ContentWidth.Board) {
                            Header(state, onToggleFollow = onToggleFollow)
                            if (state.lists.isEmpty()) {
                                Message(
                                    title = stringResource(R.string.author_no_public_lists),
                                    // Answers the question a reader actually has: what
                                    // happens to the copy they already took.
                                    body = stringResource(R.string.author_no_public_lists_body),
                                    action = null,
                                    onAction = {},
                                )
                            } else {
                                CommunityFeedList(
                                    feed = CommunityFeed.Ready(state.lists),
                                    category = null,
                                    onSelectCategory = {},
                                    onOpen = { onOpenList(CommunityRoute.CommunityList.of(it, languageTag)) },
                                    onRetry = onRetry,
                                    // Their own profile: nothing to hide or report, and nowhere else to go.
                                    onLongPress = { summary -> actionsFor = summary.takeUnless { it.mine } },
                                    showCategories = false,
                                    showAuthor = false,
                                )
                            }
                        }
                    }
                }
            }
        }
        ActionFailedSnackbar(userMessages)
        FollowRefusalSnackbar(followRefusals)

        val ready = state as? AuthorUiState.Ready
        if (ready != null && authorActionsVisible) {
            AuthorActionsSheet(
                name = ready.name,
                photoUrl = ready.photoUrl,
                onDismiss = { authorActionsVisible = false },
                hidden = hidden,
                onHideAuthor = {
                    authorActionsVisible = false
                    if (hidden) onShowAuthorAgain() else onHideAuthor()
                },
                onReport = {
                    authorActionsVisible = false
                    reportingAuthor = true
                },
                moderatorAction = moderatorAction,
                onModeratorAction = {
                    authorActionsVisible = false
                    onToggleModerator()
                },
            )
        }

        actionsFor?.let { summary ->
            ListActionsSheet(
                title = summary.shownTitle(),
                authorName = summary.authorName,
                authorPhotoUrl = summary.authorPhotoUrl,
                onDismiss = { actionsFor = null },
                // Already on their profile: there is nowhere else to go.
                onOpenAuthor = null,
                onHide = {
                    actionsFor = null
                    onHideList(summary.id, summary.title)
                },
                onReport = {
                    actionsFor = null
                    reportFor = summary
                },
            )
        }

        reportFor?.let { summary ->
            ReportDialog(
                onDismiss = { reportFor = null },
                onSend = { reason, note ->
                    reportFor = null
                    receipt.file(summary) { filed -> onReport(summary.id, summary.title, reason, note, filed) }
                },
            )
        }

        receipt.value?.let { filed ->
            ReportSentDialog(
                authorName = filed.about.authorName,
                sent = filed.sent,
                onDismiss = { receipt.value = null },
                onHideAuthor = {
                    receipt.value = null
                    onHideAuthor()
                },
            )
        }

        if (ready != null && reportingAuthor) {
            ReportDialog(
                title = stringResource(R.string.report_person, shownName(ready.name)),
                onDismiss = { reportingAuthor = false },
                onSend = { reason, note ->
                    reportingAuthor = false
                    authorReceipt.file(ready.name) { filed -> onReportAuthor(reason, note, filed) }
                },
            )
        }

        authorReceipt.value?.let { filed ->
            ReportSentDialog(
                authorName = filed.about,
                sent = filed.sent,
                title = stringResource(R.string.report_filed_title),
                onDismiss = { authorReceipt.value = null },
                onHideAuthor = {
                    authorReceipt.value = null
                    onHideAuthor()
                },
            )
        }
    }
}

@Composable
private fun AuthorTopBar(onBack: () -> Unit, onMoreClick: (() -> Unit)?) {
    val backDescription = stringResource(ThemeR.string.tier_detail_content_description_back)
    val moreDescription = stringResource(ThemeR.string.tier_detail_content_description_more)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(topBarHeight()),
        contentAlignment = Alignment.Center,
    ) {
        // The bar spans the window; back and overflow keep the body's measure,
        // or the spacer between them pushes them a screen apart.
        Row(
            modifier = Modifier
                .atMost(ContentWidth.Board)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp).semantics { contentDescription = backDescription },
            ) { BackIcon() }
            Spacer(Modifier.weight(1f))
            if (onMoreClick != null) {
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = moreDescription }
                        .testTag(AuthorTestTags.MORE),
                ) { MoreIcon() }
            }
        }
    }
}

@Composable
private fun Header(state: AuthorUiState.Ready, onToggleFollow: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AuthorFace(photoUrl = state.photoUrl, name = state.name, size = PORTRAIT_SIZE)
        Spacer(Modifier.height(12.dp))
        Text(
            text = shownName(state.name),
            modifier = Modifier.testTag(AuthorTestTags.NAME),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // Nothing at all until the server has answered. A button here before
        // then would offer to undo something nobody has done.
        val follow = state.follow
        if (follow != null) {
            Spacer(Modifier.height(16.dp))
            FollowButton(
                following = follow.following,
                onClick = onToggleFollow,
                modifier = Modifier.testTag(AuthorTestTags.FOLLOW),
            )
        }
    }
}

/**
 * Filled while it is an offer, outlined once it has been taken up.
 *
 * The outlined one stays pressable, because unfollowing has to be possible
 * from where following was, and there is nowhere else it would go.
 */
@Composable
private fun FollowButton(following: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    // Named for what the tap does: "Following" read as a state nobody could change.
    if (following) {
        OutlinedButton(onClick = onClick, modifier = modifier) {
            Text(stringResource(R.string.action_unfollow))
        }
    } else {
        Button(onClick = onClick, modifier = modifier) {
            Text(stringResource(R.string.action_follow))
        }
    }
}

@Composable
private fun Message(title: String, body: String, action: String?, onAction: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp)
            .padding(bottom = 96.dp)
            .testTag(AuthorTestTags.MESSAGE),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (action != null) {
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onAction) { Text(action) }
        }
    }
}

private val previewLists = listOf(
    PublishedListSummary(
        id = "1",
        title = "Every A24 film",
        authorUid = "u1",
        authorName = "Olena M.",
        category = ListCategory.FilmTv.id,
        itemCount = 34,
        tierColors = listOf("#B03A32", "#C06A25", "#B79A1F"),
        updatedAtMillis = 0,
    ),
)

@Preview(showBackground = true, heightDp = 620)
@Composable
private fun AuthorPreview() = TierYourLifeTheme {
    AuthorScreenContent(
        state = AuthorUiState.Ready(name = "Olena M.", photoUrl = null, lists = previewLists),
        onBack = {},
        onOpenList = {},
        onRetry = {},
    )
}

@Preview(showBackground = true, heightDp = 620)
@Composable
private fun AuthorEmptyDarkPreview() = TierYourLifeTheme(true) {
    AuthorScreenContent(
        state = AuthorUiState.Ready(name = "Olena", photoUrl = null, lists = emptyList()),
        onBack = {},
        onOpenList = {},
        onRetry = {},
    )
}
