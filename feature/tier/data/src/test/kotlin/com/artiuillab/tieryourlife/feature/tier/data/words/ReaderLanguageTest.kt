package com.artiuillab.tieryourlife.feature.tier.data.words

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [32], qualifiers = "fa-rIR")
class ReaderLanguageTest {
    private val preferences = FakeAppPreferences()
    private val language = ReaderLanguage(InstrumentationRegistry.getInstrumentation().targetContext, preferences)

    @Test fun thePhonesLanguage_isTheReadersOwn_untilAnotherIsChosen() {
        assertEquals("fa", language.unspoken())
        preferences.setLanguageTag("en")
        assertNull(language.unspoken())
        preferences.setLanguageTag(null)
        assertEquals("fa", language.unspoken())
    }

    @Test fun aPhoneTurnedToAnotherLanguage_isAskedAgain() {
        assertEquals("fa", language.unspoken())
        RuntimeEnvironment.setQualifiers("ru-rRU")
        assertNull("the app is written in it", language.unspoken())
        RuntimeEnvironment.setQualifiers("it-rIT")
        assertEquals("it", language.unspoken())
    }
}
