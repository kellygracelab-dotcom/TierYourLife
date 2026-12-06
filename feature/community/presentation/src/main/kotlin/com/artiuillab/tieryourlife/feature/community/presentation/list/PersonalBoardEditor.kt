package com.artiuillab.tieryourlife.feature.community.presentation.list

import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.core.theme.messages.UserMessages
import com.artiuillab.tieryourlife.core.theme.messages.guard
import com.artiuillab.tieryourlife.feature.community.presentation.list.components.PrivateRankingProgress
import com.artiuillab.tieryourlife.feature.tier.domain.model.BoardFull
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal val CommunityListUiState.Success.canEditPersonalCopy: Boolean get() = !own && !arriving && !saving

internal class PersonalBoardEditor(
    private val state: MutableStateFlow<CommunityListUiState>,
    private val progress: PrivateRankingProgress,
    private val scope: CoroutineScope,
    private val messages: UserMessages,
    private val open: suspend (ListNotice.OpenBoard) -> Unit,
) {
    fun edit(edit: ReaderBoardEdit, languageTag: String) {
        val current = state.value as? CommunityListUiState.Success ?: return
        if (!current.canEditPersonalCopy || !edit.changesBoard()) return
        val owner = progress.ownerKey
        state.value = current.copy(saving = true)
        scope.launch {
            try {
                messages.guard("Editing a personal copy") {
                    try {
                        val destination = progress.editCopy(edit, current, languageTag)
                        if (progress.isCurrentOwner && progress.ownerKey == owner) open(destination)
                    } catch (full: BoardFull) {
                        messages.send(UserMessage.BoardFull(TierList.MAX_CARDS, full.added > 0))
                    }
                }
            } finally {
                state.update { if (it is CommunityListUiState.Success) it.copy(saving = false) else it }
            }
        }
    }
}
