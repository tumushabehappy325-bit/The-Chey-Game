package com.arcade.tictactoe

import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

class TextRulesTest {
    @Test
    fun userFacingStringsAvoidRestrictedCharacters() {
        val strings = File("src/main/res/values/strings.xml").readText()
        val emDash = String(Character.toChars(0x2014))
        assertFalse(strings.contains(emDash))
        assertFalse(strings.contains("**"))
    }
}
