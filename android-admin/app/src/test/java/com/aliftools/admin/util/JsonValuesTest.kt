package com.aliftools.admin.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JsonValuesTest {

    @Test
    fun `reads gson doubles`() {
        assertEquals(12, (12.0 as Any?).asIntOrNull())
    }

    @Test
    fun `reads pdo numeric strings`() {
        assertEquals(12, ("12" as Any?).asIntOrNull())
        assertEquals(40, ("40.00" as Any?).asIntOrNull())
    }

    @Test
    fun `rejects blank and non numeric values`() {
        assertNull(("" as Any?).asIntOrNull())
        assertNull(("nid-make" as Any?).asIntOrNull())
        assertNull((null as Any?).asIntOrNull())
    }
}
