package com.artiuillab.tieryourlife.feature.community.presentation.list

import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.core.theme.messages.UserMessages
import com.artiuillab.tieryourlife.feature.tier.domain.model.BoardFull
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

internal val CommunityListUiState.Success.canEditPersonalCopy: Boolean get() = !own && !arriving && !saving && !peeking

internal class PersonalBoardEditor(
    private val state: MutableStateFlow<CommunityListUiState>,
    private val history: ReaderHistory,
    private val scope: CoroutineScope,
    private val messages: UserMessages,
) {
    fun edit(edit: ReaderBoardEdit) {
        val current = state.value as? CommunityListUiState.Success ?: return
        if (!current.canEditPersonalCopy || !edit.changesBoard()) return
        try {
            val changed = edit.preview(current.shown)
            history.apply(changed)
            val added = changed.tiers.sumOf { it.items.size } - current.shown.tiers.sumOf { it.items.size }
            val requested = when (edit) {
                is ReaderBoardEdit.Catalogue -> edit.items.size
                is ReaderBoardEdit.Manual -> maxOf(1, edit.photos.size)
                else -> 0
            }
            if (added < requested) scope.launch { messages.send(UserMessage.BoardFull(TierList.MAX_CARDS, true)) }
        } catch (_: BoardFull) {
            scope.launch { messages.send(UserMessage.BoardFull(TierList.MAX_CARDS, false)) }
        }
    }
}
