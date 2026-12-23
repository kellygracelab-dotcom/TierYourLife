package com.artiuillab.tieryourlife.navigation

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CoverOrMainTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var glanceable by mutableStateOf(false)
    private lateinit var main: NavHostController
    private lateinit var cover: NavHostController

    private fun open() = composeRule.setContent {
        CoverOrMain(
            glanceable = glanceable,
            cover = {
                cover = rememberNavController()
                NavHost(cover, startDestination = "lists") {
                    composable("lists") { Text("Cover lists") }
                    composable("list") { Text("Cover list") }
                }
            },
        ) {
            main = rememberNavController()
            NavHost(main, startDestination = "community") {
                composable("community") { Text("Community") }
                composable("result") { Text("Game result") }
            }
        }
    }

    private fun turn(toCover: Boolean) {
        composeRule.runOnIdle { glanceable = toCover }
        composeRule.waitForIdle()
    }

    @Test
    fun aGamesResult_isStillThere_afterALookAtTheCover() {
        open()
        composeRule.runOnIdle { main.navigate("result") }
        composeRule.onNodeWithText("Game result").assertIsDisplayed()

        turn(toCover = true)
        composeRule.onNodeWithText("Cover lists").assertIsDisplayed()
        turn(toCover = false)

        composeRule.onNodeWithText("Game result").assertIsDisplayed()
    }

    @Test
    fun theCover_startsAfreshEachTime() {
        glanceable = true
        open()
        composeRule.runOnIdle { cover.navigate("list") }
        composeRule.onNodeWithText("Cover list").assertIsDisplayed()

        turn(toCover = false)
        turn(toCover = true)

        composeRule.onNodeWithText("Cover lists").assertIsDisplayed()
    }
}
