package com.artiuillab.tieryourlife.feature.tier.board.components.drag

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.LocalLargePictures
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.LocalPictureTap
import com.artiuillab.tieryourlife.feature.tier.board.components.picture.onPress
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.ItemTile
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.spokenName
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem

/** Nothing on this board is ever lifted: neither a card nor a tier answers a long press. */
internal val LocalCardsStay = staticCompositionLocalOf { false }

/** A card where nothing can be placed: a tap opens its picture, and one without a picture is only read. */
@Composable
internal fun ShownTile(item: TierItem, width: Dp, height: Dp, modifier: Modifier = Modifier) {
    val view = LocalPictureTap.current
    val pictures = LocalLargePictures.current
    val picture = item.imageUrl
    val spoken = item.spokenName()
    val tap = if (view == null || picture == null) {
        Modifier.semantics(mergeDescendants = true) { contentDescription = spoken }
    } else {
        Modifier
            .onPress(picture) { pictures?.ask(picture) }
            .clickable(onClickLabel = stringResource(R.string.view_picture), role = Role.Button) { view(item.id) }
            .semantics(mergeDescendants = true) { contentDescription = spoken }
    }
    Box(modifier.testTag(TierDetailTestTags.tile(item.id)).then(tap)) { ItemTile(item, width, height) }
}
