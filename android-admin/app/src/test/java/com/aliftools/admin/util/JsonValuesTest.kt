package com.aliftools.admin.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JsonValuesTest {
    @Test
    fun `parses numeric strings and numbers`() {
        assertEquals(42, (42 as Any?).asIntOrNull())
        assertEquals(42, ("42" as Any?).asIntOrNull())
        assertEquals(42, (42.0 as Any?).asIntOrNull())
        assertEquals(42L, ("42" as Any?).asLongOrNull())
    }

    @Test
    fun `returns null for non numeric values`() {
        assertNull((null as Any?).asIntOrNull())
        assertNull(("abc" as Any?).asIntOrNull())
        assertNull(("" as Any?).asIntOrNull())
    }
}
