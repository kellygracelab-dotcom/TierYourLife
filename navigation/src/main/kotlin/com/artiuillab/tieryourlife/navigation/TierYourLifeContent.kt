package com.artiuillab.tieryourlife.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import com.artiuillab.tieryourlife.core.settings.ThemeChoice
import com.artiuillab.tieryourlife.core.theme.layout.LocalWindowShape
import com.artiuillab.tieryourlife.feature.account.presentation.erased.AccountErasedNoticeHost
import com.artiuillab.tieryourlife.feature.community.presentation.section.ProvideSections
import com.artiuillab.tieryourlife.feature.push.domain.PushOpen
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.rememberStartOnCommunity

/**
 * A cover screen gets an app of its own rather than the app with most of its
 * controls refusing. The two meet here: what the cover hands over, and the
 * board the main screen was on, are kept above both and outlive the
 * activity being made again each time the phone folds or opens. So do the
 * sections both name and draw.
 */
@Composable
fun TierYourLifeContent(
    themeChoice: ThemeChoice,
    onThemeChoiceChange: (ThemeChoice) -> Unit,
    languageTag: String?,
    onLanguageTagChange: (String?) -> Unit,
    /** Where a tapped notification asked to go, until it has been gone to. */
    opening: PushOpen? = null,
    onOpened: () -> Unit = {},
) {
    var handOff by rememberSaveable(stateSaver = HandOffSaver) { mutableStateOf<HandOff?>(null) }
    var boardOnMain by rememberSaveable { mutableStateOf<Long?>(null) }

    ProvideSections {
        CoverOrMain(
            glanceable = LocalWindowShape.current.isGlanceable,
            cover = {
                CoverHost(
                    handOff = handOff,
                    onHandOff = { subject -> handOff = HandOff(subject, System.currentTimeMillis()) },
                    onCancelHandOff = { handOff = null },
                    boardOnMain = boardOnMain,
                )
            },
        ) {
            val wanted = HandOffRules.stillWanted(handOff, System.currentTimeMillis())
            // Too late is dropped here, not shown again the next time the phone shuts.
            if (handOff != null && wanted == null) LaunchedEffect(handOff) { handOff = null }
            // Asked of the database before the first screen is drawn, so nobody sees Your lists flash past.
            val startOnCommunity = rememberStartOnCommunity()
            if (startOnCommunity != null) {
                TierYourLifeNavHost(
                    themeChoice = themeChoice,
                    onThemeChoiceChange = onThemeChoiceChange,
                    languageTag = languageTag,
                    onLanguageTagChange = onLanguageTagChange,
                    // The phone opening is the signal: the window stops being a cover.
                    handOff = wanted,
                    onHandOffDone = { handOff = null },
                    onBoardShown = { boardOnMain = it },
                    startOnCommunity = startOnCommunity,
                    opening = opening,
                    onOpened = onOpened,
                )
            }
        }
        AccountErasedNoticeHost()
    }
}

/**
 * One of the two apps. The cover starts afresh each time the phone shuts: where it was last time
 * is not where the person is now. The main screen keeps its place, also when the window turns into
 * a cover and back without the activity being made again.
 */
@Composable
internal fun CoverOrMain(glanceable: Boolean, cover: @Composable () -> Unit, main: @Composable () -> Unit) {
    val modes = rememberSaveableStateHolder()
    if (glanceable) {
        modes.SaveableStateProvider(COVER_STATE, cover)
    } else {
        LaunchedEffect(Unit) { modes.removeState(COVER_STATE) }
        modes.SaveableStateProvider(MAIN_STATE, main)
    }
}

private const val COVER_STATE = "cover"
private const val MAIN_STATE = "main"
