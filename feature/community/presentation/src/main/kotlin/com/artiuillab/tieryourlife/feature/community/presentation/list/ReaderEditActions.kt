package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.tier.board.components.sheets.TierEditorSheet
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.core.theme.R as ThemeR
import com.artiuillab.tieryourlife.feature.tier.board.R as BoardR

internal class ReaderEditActions(
    val addCards: (() -> Unit)? = null,
    val addTier: (() -> Unit)? = null,
    val askToRemove: ((Long) -> Unit)? = null,
    val editTier: (Long, String, String?, String, String) -> Unit = { _, _, _, _, _ -> },
)

@Composable
internal fun readerEditActions(
    loaded: CommunityListUiState.Success?,
    edit: ((ReaderBoardEdit) -> Unit)?,
    cardPicker: ReaderCardPicker?,
    signIn: () -> Unit,
): ReaderEditActions {
    if (loaded == null || !loaded.canEditPersonalCopy || edit == null) return ReaderEditActions()
    var pickingCards by rememberSaveable { mutableStateOf(false) }
    var removingTierId by rememberSaveable { mutableStateOf<Long?>(null) }
    var addingTier by rememberSaveable { mutableStateOf(false) }
    if (pickingCards && cardPicker != null) {
        cardPicker(
            loaded.shown.copy(category = loaded.section), { pickingCards = false }, { edit(ReaderBoardEdit.Catalogue(it)) },
            { title, photos -> edit(ReaderBoardEdit.Manual(title, photos)) }, signIn,
        )
    }
    if (addingTier) {
        TierEditorSheet(onDismiss = { addingTier = false }, onSave = { label, caption, light, dark ->
            addingTier = false
            edit(ReaderBoardEdit.TierDetails(null, label, caption, light, dark))
        })
    }
    val removing = loaded.shown.tiers.firstOrNull { it.id == removingTierId && !it.isPool }
    if (removing != null) ConfirmTierRemoval(removing, dismiss = { removingTierId = null }, remove = {
        removingTierId = null
        edit(ReaderBoardEdit.RemoveTier(removing))
    })
    return ReaderEditActions(
        addCards = cardPicker?.let { { pickingCards = true } },
        addTier = if (loaded.shown.hasRoomForATier) ({ addingTier = true }) else null,
        askToRemove = { removingTierId = it },
        editTier = { id, label, caption, light, dark ->
            loaded.shown.tiers.find { it.id == id }?.let { edit(ReaderBoardEdit.TierDetails(it, label, caption, light, dark)) }
        },
    )
}

@Composable
private fun ConfirmTierRemoval(tier: Tier, dismiss: () -> Unit, remove: () -> Unit) {
    AlertDialog(
        onDismissRequest = dismiss,
        modifier = Modifier.testTag(CommunityListTestTags.REMOVE_TIER_DIALOG),
        title = { Text(stringResource(BoardR.string.tier_editor_remove)) },
        text = { Text(stringResource(R.string.community_remove_tier_body, tier.label)) },
        confirmButton = { TextButton(onClick = remove, modifier = Modifier.testTag(CommunityListTestTags.REMOVE_TIER_CONFIRM)) { Text(stringResource(BoardR.string.tier_editor_remove)) } },
        dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(ThemeR.string.action_cancel)) } },
    )
}
