package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components.BoardPublicationDialogs
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * QA A-Z1: a refusal came up under the preview's title, "How this will be
 * published", with OK and Cancel, and said nothing about what had happened.
 * A refusal is its own sentence; Cancel only beside an action.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-port-xhdpi")
class PublicationRefusalScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun show(refusal: PublishError) {
        composeRule.setContent {
            TierYourLifeTheme(darkTheme = false) {
                BoardPublicationDialogs(
                    state = BoardPublicationState(error = refusal),
                    signedIn = true,
                    onConfirm = {},
                    onDismissPreview = {},
                    onPublic = {},
                    onDismissOffer = {},
                    onDismissError = {},
                    onRecheckOriginal = {},
                    onUpdateOverElsewhere = {},
                    onSignIn = {},
                )
            }
        }
        composeRule.waitForIdle()
    }

    private fun capture(name: String) = captureScreenRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)

    @Test
    fun offline() {
        show(PublishError.Offline)
        capture("publication_refused_offline")
        composeRule.onNodeWithText("How this will be published").assertDoesNotExist()
        composeRule.onNodeWithText("Cancel").assertDoesNotExist()
    }

    @Test
    fun rulesNotAccepted() {
        show(PublishError.RulesNotAccepted)
        capture("publication_refused_rules")
        composeRule.onNodeWithText("How this will be published").assertDoesNotExist()
        composeRule.onNodeWithText("Cancel").assertDoesNotExist()
    }

    @Test
    fun changedElsewhere_keepsCancelBesideItsUpdate() {
        show(PublishError.ChangedElsewhere)
        capture("publication_refused_changed_elsewhere")
        composeRule.onNodeWithText("Cancel").assertExists()
        composeRule.onNodeWithText("Update").assertExists()
    }

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F))
    }
}
