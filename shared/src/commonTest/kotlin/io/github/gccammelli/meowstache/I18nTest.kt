package io.github.gccammelli.meowstache

import kotlin.test.Test
import kotlin.test.assertEquals

class I18nTest {
    @Test fun fillsValuesIntoEnglishText() {
        assertEquals("Mochi visited Robbie 3 times", t("{0} visited {1} {2} times", "Mochi", "Robbie", 3))
        assertEquals("Clear all", t("Clear all"))
    }
}
