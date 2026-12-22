package com.banglish.keyboard

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DictionaryManagerTest {

    @Before
    fun loadDictionary() {
        val context = InstrumentationRegistry
            .getInstrumentation()
            .targetContext
        DictionaryManager.load(context)
        assertTrue("Dictionary did not load", DictionaryManager.isLoaded())
    }

    @Test
    fun dictionaryContainsWords() {
        assertTrue("Dictionary is empty", DictionaryManager.getWordCount() > 0)
    }

    @Test
    fun amiConvertsToBangla() {
        assertEquals("আমি", DictionaryManager.transliterate("ami"))
    }

    @Test
    fun bhaloConvertsToBangla() {
        assertEquals("ভালো", DictionaryManager.transliterate("bhalo"))
    }

    @Test
    fun valoConvertsToBangla() {
        assertEquals("ভালো", DictionaryManager.transliterate("valo"))
    }

    @Test
    fun engineConvertsToBanglish() {
        assertEquals("engine", DictionaryManager.toBanglish("ইঞ্জিন"))
    }

    @Test
    fun helloConvertsToBanglish() {
        assertEquals("hello", DictionaryManager.toBanglish("হ্যালো"))
    }

    @Test
    fun suggestionsContainExpectedWord() {
        assertTrue(
            "ami suggestions missing আমি",
            DictionaryManager.getBanglaSuggestions("ami").contains("আমি")
        )
    }

    @Test
    fun banglishSuggestionsExist() {
        assertTrue(
            "ভালো suggestions missing",
            DictionaryManager.getBanglishSuggestions("ভালো").contains("bhalo")
        )
    }
}
