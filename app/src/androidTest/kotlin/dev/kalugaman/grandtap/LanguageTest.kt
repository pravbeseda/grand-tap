package dev.kalugaman.grandtap

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LanguageTest {
    /** The libraries bring texts in many languages, and Android would take the app for a German one. */
    @Test
    fun takesTheFirstLanguageOfThePhoneThatTheAppKnows() {
        assertEquals("Сохранить", save("de-DE,ru-RU"))
        assertEquals("Сохранить", save("ru-RU,en-US"))
        assertEquals("Save", save("en-GB,ru-RU"))
        assertEquals("Save", save("de-DE,fr-FR"))
    }

    private fun save(languages: String): String {
        val phone = Configuration().apply { setLocales(LocaleList.forLanguageTags(languages)) }
        return ApplicationProvider.getApplicationContext<Context>().createConfigurationContext(phone).getString(R.string.save)
    }
}
