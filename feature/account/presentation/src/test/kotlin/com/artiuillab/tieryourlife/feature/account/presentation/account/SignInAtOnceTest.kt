package com.artiuillab.tieryourlife.feature.account.presentation.account

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Sent here by a window that has said what the account is for (UX review 23.12, item 8). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SignInAtOnceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val state = mutableStateOf(AccountUiState(account = Account.Guest))
    private var asked = 0
    private var over = 0
    private var quiet = false

    @Test
    fun itAsksOnce_staysOutOfTheWay_andGoesBackWhenItIsOver() {
        show()
        composeRule.runOnIdle {
            assertEquals(1, asked)
            assertTrue(quiet)
            state.value = state.value.copy(signingIn = true)
        }
        composeRule.runOnIdle {
            assertEquals(0, over)
            state.value = state.value.copy(signingIn = false, signInOver = true)
        }
        composeRule.runOnIdle {
            assertEquals(1, asked)
            assertEquals(1, over)
        }
    }

    @Test
    fun whenItGoesWrong_thePageIsThereToTryAgain() {
        show()
        state.value = state.value.copy(notice = AccountNotice.SignInFailed)
        composeRule.runOnIdle { state.value = state.value.copy(notice = null) }
        composeRule.runOnIdle {
            assertFalse(quiet)
            assertEquals(0, over)
        }
    }

    private fun show() = composeRule.setContent { quiet = signInAtOnce(state.value, onSignIn = { asked++ }, onOver = { over++ }) }
}
