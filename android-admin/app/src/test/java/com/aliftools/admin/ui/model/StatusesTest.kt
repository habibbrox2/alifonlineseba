package com.aliftools.admin.ui.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusesTest {

    @Test
    fun `notification statuses have Bengali labels not color-only`() {
        assertEquals("কিউ", Statuses.of("queued").label)
        assertEquals("প্রসেসিং", Statuses.of("processing").label)
        assertEquals("পাঠানো", Statuses.of("sent").label)
        assertEquals("ডেড", Statuses.of("dead").label)
    }

    @Test
    fun `processing is in flight and settled statuses are not`() {
        assertTrue(Statuses.of("processing").inFlight)
        assertTrue(Statuses.of("queued").inFlight)
        assertFalse(Statuses.of("sent").inFlight)
        assertFalse(Statuses.of("dead").inFlight)
    }

    @Test
    fun `active category has success label`() {
        assertEquals("সক্রিয়", Statuses.of("active").label)
        assertEquals("নিষ্ক্রিয়", Statuses.of("inactive").label)
    }
}
