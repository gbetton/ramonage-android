package com.gbetton.ramonage.feature.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionTest {
    private fun version(text: String) = AppVersion.parse(text)!!

    @Test
    fun `compares the numbers, not the text`() {
        assertTrue(version("0.1.0.100") > version("0.1.0.57"))
        assertTrue(version("0.10.0") > version("0.9.9"))
        assertTrue(version("0.2.0") > version("0.1.0.57"))
        assertTrue(version("0.1.0.1") > version("0.1.0"))
        assertEquals(0, version("0.1").compareTo(version("0.1.0")))
    }

    @Test
    fun `reads only numbers`() {
        assertEquals("0.1.0.57", version("0.1.0.57").toString())
        listOf("", "0.1.", "0.1-beta", "0.-1", "99999999999").forEach { assertNull(it, AppVersion.parse(it)) }
    }
}
