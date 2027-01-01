package com.artiuillab.tieryourlife.feature.tier.presentation.topicpicker

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.CenteredContent
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.core.theme.layout.statusBarRoom
import com.artiuillab.tieryourlife.core.theme.layout.systemBarsContentPadding
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.core.theme.ui.ActionFailedSnackbar
import com.artiuillab.tieryourlife.core.theme.ui.BackIcon
import com.artiuillab.tieryourlife.core.theme.ui.PlusIcon
import com.artiuillab.tieryourlife.feature.community.domain.model.Topic
import com.artiuillab.tieryourlife.feature.community.domain.model.TopicStatus
import com.artiuillab.tieryourlife.feature.tier.board.common.sectionLabel
import com.artiuillab.tieryourlife.feature.tier.domain.model.ListCategory
import com.artiuillab.tieryourlife.feature.tier.presentation.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

private val ROW_CORNER = 12.dp

/**
 * Where a board goes in the community: an existing topic found by typing, a
 * new one named here and left for a moderator, or none. The section chips on
 * the settings screen stay required; this is the word inside the section.
 */
@Composable
fun TopicPickerScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    /** Back to the list's settings with its Section sheet open: a topic lives inside a section. */
    onChooseSection: () -> Unit = onBack,
    viewModel: TopicPickerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.saved) {
        if (state.saved) onSaved()
    }

    TopicPickerScreenContent(
        state = state,
        onBack = onBack,
        onDone = viewModel::save,
        onQueryChange = viewModel::onQueryChange,
        onChoose = viewModel::choose,
        onChooseNone = viewModel::chooseNone,
        proposing = ProposingCalls(
            onStart = viewModel::startProposing,
            onChange = viewModel::onProposalChange,
            onSend = viewModel::propose,
            onClose = viewModel::stopProposing,
        ),
        onChooseSection = onChooseSection,
        userMessages = viewModel.userMessages,
    )
}

/** What the in-place name field of Propose a topic does. */
class ProposingCalls(
    val onStart: () -> Unit = {},
    val onChange: (String) -> Unit = {},
    val onSend: () -> Unit = {},
    val onClose: () -> Unit = {},
)

@Composable
fun TopicPickerScreenContent(
    state: TopicPickerUiState,
    onBack: () -> Unit,
    onDone: () -> Unit,
    onQueryChange: (String) -> Unit = {},
    onChoose: (Topic) -> Unit = {},
    onChooseNone: () -> Unit = {},
    proposing: ProposingCalls = ProposingCalls(),
    onChooseSection: () -> Unit = {},
    userMessages: Flow<UserMessage> = emptyFlow(),
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .testTag(TopicPickerTestTags.SCREEN),
    ) {
        Column(Modifier.fillMaxSize()) {
            TopBar(onBack = onBack, onDone = onDone, enabled = !state.saving)
            CenteredContent(ContentWidth.Reading, modifier = Modifier.fillMaxSize()) {
                if (!state.needsSection) {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = onQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag(TopicPickerTestTags.QUERY),
                        placeholder = { Text(stringResource(R.string.topic_picker_hint)) },
                        singleLine = true,
                    )
                }
                if (state.searching) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                }
                val listState = rememberLazyListState()
                // Topics found come in above the rows already shown; the list starts over from its first line
                // rather than keep its place on a row now further down, which left the first ones under the field.
                LaunchedEffect(state.results, state.suggestion) { listState.scrollToItem(0) }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding(),
                    state = listState,
                    contentPadding = systemBarsContentPadding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 8.dp),
                ) {
                    if (state.needsSection) {
                        item(key = "section") { ChooseSectionRow(onChooseSection) }
                        return@LazyColumn
                    }
                    // Every topic here is the board's section's: said once, not under each one.
                    state.section?.let { section ->
                        item(key = "in-section") { InSection(section) }
                    }
                    currentTopic(state.chosen)
                    val suggestion = state.suggestion
                    if (suggestion != null && !state.chosen.names(suggestion)) {
                        item(key = "suggestion") {
                            ChoiceRow(
                                title = stringResource(R.string.topic_picker_suggestion, suggestion.name),
                                subtitle = null,
                                selected = false,
                                onClick = { onChoose(suggestion) },
                                testTag = TopicPickerTestTags.SUGGESTION,
                            )
                        }
                    }
                    val mine = state.mineHere.filterNot { state.chosen.names(it) }
                    if (mine.isNotEmpty()) {
                        item(key = "mine-header") { SectionHeader(stringResource(R.string.topic_picker_yours)) }
                        items(mine, key = { "mine-" + it.id }) { topic ->
                            ChoiceRow(
                                title = topic.name,
                                subtitle = topic.standing(),
                                selected = state.chosen.names(topic),
                                // Turned down or folded away: nothing to file under any more.
                                enabled = topic.status == TopicStatus.Approved || topic.pending,
                                onClick = { onChoose(topic) },
                                testTag = TopicPickerTestTags.topic(topic.id),
                            )
                        }
                    }
                    val others = state.results.filterNot { found -> state.chosen.names(found) || state.mine.any { it.id == found.id } }
                    items(others, key = { "found-" + it.id }) { topic ->
                        ChoiceRow(
                            title = topic.name,
                            subtitle = null,
                            selected = false,
                            onClick = { onChoose(topic) },
                            testTag = TopicPickerTestTags.topic(topic.id),
                        )
                    }
                    item(key = "none") {
                        ChoiceRow(
                            title = stringResource(R.string.topic_picker_none),
                            subtitle = stringResource(R.string.topic_picker_none_sub),
                            selected = state.chosen == TopicChoice.None,
                            onClick = onChooseNone,
                            testTag = TopicPickerTestTags.NONE,
                        )
                    }
                    item(key = "propose") { ProposeTopic(state, proposing) }
                }
            }
        }
        ActionFailedSnackbar(userMessages)
    }
}

private fun TopicChoice.names(topic: Topic): Boolean = this is TopicChoice.Known && this.topic.id == topic.id

/** The board's own topic leads, a proposed one marked new, so it is never lost among the section's. */
private fun LazyListScope.currentTopic(chosen: TopicChoice) {
    val name = when (chosen) {
        TopicChoice.None -> return
        is TopicChoice.Known -> chosen.topic.name
        is TopicChoice.New -> chosen.name
    }
    val waiting = chosen is TopicChoice.New || (chosen as? TopicChoice.Known)?.topic?.pending == true
    item(key = "current") {
        ChoiceRow(
            title = if (waiting) stringResource(R.string.topic_picker_marked_new, name, stringResource(R.string.publish_sheet_new)) else name,
            subtitle = if (waiting) stringResource(R.string.topic_picker_waiting) else null,
            selected = true,
            onClick = {},
            testTag = TopicPickerTestTags.CURRENT,
        )
    }
}

/** As Propose a section closes the Section sheet: a line, last, that opens the name field in place. */
@Composable
private fun ProposeTopic(state: TopicPickerUiState, calls: ProposingCalls) {
    val proposal = state.proposal
    if (proposal == null) {
        TextButton(
            onClick = calls.onStart,
            modifier = Modifier
                .padding(top = 4.dp)
                .testTag(TopicPickerTestTags.PROPOSE),
        ) {
            PlusIcon(18.dp, MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.publish_sheet_propose_topic), modifier = Modifier.padding(start = 8.dp))
        }
        return
    }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        OutlinedTextField(
            value = proposal,
            onValueChange = calls.onChange,
            modifier = Modifier.fillMaxWidth().testTag(TopicPickerTestTags.PROPOSAL),
            placeholder = { Text(stringResource(R.string.publish_sheet_topic_name)) },
            singleLine = true,
            enabled = state.canCreate,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { calls.onSend() }),
        )
        Text(
            text = if (state.canCreate) {
                stringResource(R.string.topic_picker_create_note) + " " +
                    pluralStringResource(R.plurals.topic_picker_pending_count, state.pendingCount, state.pendingCount, state.pendingLimit)
            } else {
                stringResource(R.string.topic_picker_limit)
            },
            modifier = Modifier.padding(top = 6.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = calls.onClose) { Text(stringResource(ThemeR.string.action_cancel)) }
            TextButton(
                onClick = calls.onSend,
                enabled = state.canCreate && cleanTopicName(proposal) != null,
                modifier = Modifier.testTag(TopicPickerTestTags.PROPOSAL_SEND),
            ) { Text(stringResource(R.string.publish_sheet_propose_topic)) }
        }
    }
}

/** No section yet: there are no topics to show, only the way to the Section sheet. */
@Composable
private fun ChooseSectionRow(onClick: () -> Unit) {
    ChoiceRow(
        title = stringResource(R.string.topic_picker_choose_section),
        subtitle = null,
        selected = false,
        onClick = onClick,
        testTag = TopicPickerTestTags.CHOOSE_SECTION,
    )
}

@Composable
private fun InSection(section: String) {
    Text(
        text = stringResource(R.string.topic_picker_in_section, sectionLabel(section)),
        modifier = Modifier.padding(start = 16.dp, bottom = 4.dp).testTag(TopicPickerTestTags.IN_SECTION),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Topic.standing(): String? = when (status) {
    TopicStatus.Pending -> stringResource(R.string.topic_picker_waiting)
    TopicStatus.Approved -> null
    TopicStatus.Rejected -> stringResource(R.string.topic_picker_rejected)
    TopicStatus.Merged -> stringResource(R.string.topic_picker_merged)
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ChoiceRow(
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    enabled: Boolean = true,
) {
    val tint = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val text = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(ROW_CORNER))
            .background(tint)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge, color = text, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TopBar(onBack: () -> Unit, onDone: () -> Unit, enabled: Boolean) {
    val backDescription = stringResource(ThemeR.string.tier_detail_content_description_back)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarRoom()
            .height(56.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(48.dp)
                .semantics { contentDescription = backDescription }
                .testTag(TopicPickerTestTags.BACK),
        ) { BackIcon() }
        Text(
            text = stringResource(R.string.topic_picker_title),
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        TextButton(onClick = onDone, enabled = enabled, modifier = Modifier.testTag(TopicPickerTestTags.DONE)) {
            Text(stringResource(R.string.topic_picker_done))
        }
    }
}

@Preview(showBackground = true, showSystemUi = true, device = "id:pixel_9")
@Composable
private fun TopicPickerPreview() = TierYourLifeTheme {
    TopicPickerScreenContent(
        state = TopicPickerUiState(
            title = "Oscar films 2025",
            query = "Osc",
            results = listOf(
                Topic(id = "t1", name = "Oscars", section = ListCategory.FilmTv.id, status = TopicStatus.Approved),
                Topic(id = "t2", name = "Oscar snubs", section = ListCategory.FilmTv.id, status = TopicStatus.Approved),
            ),
            mine = listOf(Topic(id = "t9", name = "Kharkiv restaurants", section = null, status = TopicStatus.Pending)),
            chosen = TopicChoice.Known(Topic(id = "t1", name = "Oscars", section = ListCategory.FilmTv.id, status = TopicStatus.Approved)),
        ),
        onBack = {},
        onDone = {},
    )
}
