package com.artiuillab.tieryourlife.feature.settings.presentation.components

import org.junit.Assert.assertEquals
import org.junit.Test

/** Codex AD20: what the settings say the app is in is what Android shows, and English chosen stays English. */
class LanguageOptionsTest {

    private fun tagOf(deviceTags: List<String>) = optionFor(deviceTags).persistTag

    @Test fun englishChosen_isEnglish_notTheDevice() {
        assertEquals("en", chosenOption("en").persistTag)
    }

    @Test fun anItalianPhone_readsEnglish() {
        assertEquals("en", tagOf(listOf("it-IT")))
    }

    @Test fun anItalianPhoneWithGermanSecond_readsGerman_asAndroidPicks() {
        assertEquals("de", tagOf(listOf("it-IT", "de-DE")))
    }

    @Test fun portugalsPortuguese_readsTheBrazilianText() {
        assertEquals("pt-BR", tagOf(listOf("pt-PT")))
        assertEquals("pt-BR", chosenOption("pt-PT").persistTag)
    }

    @Test fun aRegionOfALanguageWrittenHere_readsThatLanguage() {
        assertEquals("de", tagOf(listOf("de-AT")))
        assertEquals("ar", tagOf(listOf("ar-EG")))
        assertEquals("en", tagOf(listOf("en-GB", "ru-RU")))
    }

    @Test fun aStoredChoice_isFoundWhateverItsCase() {
        assertEquals("pt-BR", chosenOption("pt-br").persistTag)
        assertEquals("uk", chosenOption("uk").persistTag)
    }
}
