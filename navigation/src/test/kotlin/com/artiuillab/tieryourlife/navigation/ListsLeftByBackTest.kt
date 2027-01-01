package com.artiuillab.tieryourlife.navigation

import androidx.activity.ComponentActivity
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ListsLeftByBackTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var nav: NavHostController

    /** Each list told, with the screen that was there at that moment and whether it had settled. */
    private val told = mutableListOf<String>()

    private fun open() = composeRule.setContent {
        nav = rememberNavController()
        val lists = remember { ListsLeftByBack() }
        NavHost(
            nav,
            startDestination = "home",
            enterTransition = { fadeIn(tween(SLIDE)) },
            exitTransition = { fadeOut(tween(SLIDE)) },
        ) {
            listOf("home", "section", "picker").forEach { name -> composable(name) { Text(name) } }
            listOf("board", "theirs").forEach { name ->
                composable(name) { entry ->
                    LaunchedEffect(Unit) {
                        lists.shown(entry) {
                            val here = nav.currentBackStackEntry!!
                            told += "$name on ${here.destination.route} ${here.lifecycle.currentState}"
                        }
                    }
                    Text(name)
                }
            }
        }
        TellListsLeftByBack(nav, lists)
    }

    private fun go(vararg to: String) = to.forEach { name ->
        composeRule.runOnIdle { nav.navigate(name) }
        composeRule.waitForIdle()
    }

    private fun systemBack() {
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    @Test
    fun back_isTold_onTheScreenBeneath_onceItHasSettled() {
        open()
        go("section", "theirs")
        assertEquals(emptyList<String>(), told)

        systemBack()

        assertEquals(listOf("theirs on section RESUMED"), told)
    }

    @Test
    fun whileTheListIsStillSlidingAway_nothingIsToldYet() {
        open()
        go("board")
        composeRule.mainClock.autoAdvance = false

        composeRule.runOnUiThread { nav.popBackStack() }
        composeRule.mainClock.advanceTimeBy(SLIDE / 2L)
        assertEquals(emptyList<String>(), told)

        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        assertEquals(listOf("board on home ${Lifecycle.State.RESUMED}"), told)
    }

    @Test
    fun aScreenOverTheList_andBackToIt_isNotLeavingIt() {
        open()
        go("board", "picker")
        systemBack()
        assertEquals(emptyList<String>(), told)

        systemBack()
        assertEquals(listOf("board on home RESUMED"), told)
    }

    @Test
    fun aListReplacedByAnother_isNotLeftByBack() {
        open()
        go("theirs")
        composeRule.runOnIdle { nav.navigate("board") { popUpTo("theirs") { inclusive = true } } }
        composeRule.waitForIdle()
        assertEquals(emptyList<String>(), told)

        systemBack()
        assertEquals(listOf("board on home RESUMED"), told)
    }

    @Test
    fun theAppClosedOverTheList_isNotLeavingIt() {
        open()
        go("board")

        composeRule.activityRule.scenario.moveToState(Lifecycle.State.DESTROYED)

        assertEquals(emptyList<String>(), told)
    }

    @Test
    fun goingStraightOnToAnotherScreen_tellsNothing() {
        open()
        go("board")
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnUiThread { nav.popBackStack() }
        composeRule.mainClock.advanceTimeBy(SLIDE / 2L)
        composeRule.runOnUiThread { nav.navigate("section") }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        assertEquals(emptyList<String>(), told)
    }

    private companion object {
        const val SLIDE = 250
    }
}
