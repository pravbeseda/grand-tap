package dev.kalugaman.grandtap.home

import org.junit.Assert.assertEquals
import org.junit.Test

class AllAppsTest {
    @Test
    fun `a long name is broken where its lines are shortest, and a short one is not`() {
        val names =
            mapOf(
                "Камера" to "Камера",
                "Google Фото" to "Google Фото",
                "Моё здоровье" to "Моё здоровье",
                "Samsung Internet" to "Samsung\nInternet",
                "Мой личный кабинет" to "Мой личный\nкабинет",
                "Samsung Internet Browser Beta" to "Samsung Internet\nBrowser Beta",
                "Электросамокат" to "Электросамокат",
            )

        assertEquals(names, names.mapValues { (name, _) -> inTwoLines(name) })
    }
}
