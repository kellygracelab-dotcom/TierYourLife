package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.artiuillab.tieryourlife.feature.tier.domain.model.UntitledNames
import com.artiuillab.tieryourlife.feature.tier.presentation.R
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Codex AD37: a list made untitled in one language is untitled in every other; a name somebody typed is theirs. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UntitledNamesTest {

    private fun untitledIn(language: String): String {
        RuntimeEnvironment.setQualifiers(language)
        return ApplicationProvider.getApplicationContext<Context>().getString(R.string.default_tier_list_title)
    }

    @Test
    fun everyTranslationOfTheUntitledName_isKnown() {
        listOf("en", "ar", "de", "es", "fr", "ja", "pl", "pt-rBR", "ru", "tr", "uk").forEach { language ->
            val name = untitledIn(language)
            assertTrue("$language: $name", UntitledNames.isUntitled(name))
        }
    }

    @Test
    fun generatedBoardNameSurvivesLocaleSwitch() {
        val madeInRussian = untitledIn("ru")
        untitledIn("uk")
        assertTrue(UntitledNames.isUntitled(madeInRussian))
        assertTrue(UntitledNames.isUntitled("  ${untitledIn("uk")} "))
    }

    @Test
    fun aNameSomebodyTyped_isTheirs() {
        assertFalse(UntitledNames.isUntitled("Список фильмов детства"))
        assertFalse(UntitledNames.isUntitled("Untitled list of games"))
        assertTrue(UntitledNames.isUntitled("   "))
    }
}
