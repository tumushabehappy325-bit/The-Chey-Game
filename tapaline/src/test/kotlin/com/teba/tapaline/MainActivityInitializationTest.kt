package com.teba.tapaline

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MainActivityInitializationTest {

    @Test
    fun recordsStoreIsCreatedAfterActivityAttachment() {
        val source = File("src/main/kotlin/com/teba/tapaline/MainActivity.kt").readText()
        assertFalse(
            Regex("private\\s+val\\s+recordsStore\\s*=\\s*RecordsStore\\.getInstance\\(this\\)")
                .containsMatchIn(source)
        )
        assertTrue(source.contains("private lateinit var recordsStore: RecordsStore"))
        val onCreate = source.substringAfter("override fun onCreate(savedInstanceState: Bundle?) {")
            .substringBefore("\n    }")
        assertTrue(onCreate.contains("recordsStore = RecordsStore.getInstance(this)"))
    }
}
