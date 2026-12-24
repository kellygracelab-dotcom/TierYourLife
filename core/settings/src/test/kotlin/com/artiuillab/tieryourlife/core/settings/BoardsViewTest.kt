package com.artiuillab.tieryourlife.core.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Danylo, 24.12: the first lists come as pictures; a view somebody knows, or chose, never changes by itself. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class BoardsViewTest {

    private fun preferences() = SharedPreferencesAppPreferences(ApplicationProvider.getApplicationContext<Context>())

    @Test
    fun noListsYet_startsWithPictures_andKeepsThemAsListsCome() {
        preferences().settleBoardsView(noLists = true)
        preferences().settleBoardsView(noLists = false)
        assertTrue(preferences().boardsAsPictures())
    }

    @Test
    fun listsAlreadyThere_stayRows_evenOnceTheyAreGone() {
        preferences().settleBoardsView(noLists = false)
        preferences().settleBoardsView(noLists = true)
        assertFalse(preferences().boardsAsPictures())
    }

    @Test
    fun aViewChosenByHand_isNeverTouched() {
        preferences().setBoardsAsPictures(false)
        preferences().settleBoardsView(noLists = true)
        assertFalse(preferences().boardsAsPictures())

        preferences().setBoardsAsPictures(true)
        preferences().settleBoardsView(noLists = false)
        assertTrue(preferences().boardsAsPictures())
    }
}
