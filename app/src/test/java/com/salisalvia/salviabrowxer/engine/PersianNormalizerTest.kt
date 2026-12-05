package com.salisalvia.salviabrowxer.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PersianNormalizerTest {
    @Test
    fun `arabic yeh and keh map to persian`() {
        assertEquals("سایت", PersianNormalizer.normalize("سايت"))
        assertEquals("کتاب", PersianNormalizer.normalize("كتاب"))
    }

    @Test
    fun `eastern digits map to ascii`() {
        assertEquals("123", PersianNormalizer.normalize("۱۲۳"))
        assertEquals("456", PersianNormalizer.normalize("٤٥٦"))
    }

    @Test
    fun `containsNormalized matches across variants`() {
        assertTrue(PersianNormalizer.containsNormalized("سايت example", "سایت"))
        assertTrue(PersianNormalizer.containsNormalized("https://Example.COM", "example"))
    }

    @Test
    fun `empty needle matches everything`() {
        assertTrue(PersianNormalizer.containsNormalized("anything", ""))
        assertTrue(PersianNormalizer.containsNormalized("anything", null))
    }
}