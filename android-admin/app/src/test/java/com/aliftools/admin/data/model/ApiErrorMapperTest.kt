package com.aliftools.admin.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiErrorMapperTest {

    @Test
    fun `parses message and errors envelope`() {
        val body = """
            {"success":false,"message":"ভ্যালিডেশন ব্যর্থ","errors":{"name":["নাম আবশ্যক","নাম ছোট"],"sort_order":["সংখ্যা হতে হবে"]}}
        """.trimIndent()

        val info = ApiErrorMapper.parse(body)

        assertEquals("ভ্যালিডেশন ব্যর্থ", info.message)
        assertEquals(listOf("নাম আবশ্যক", "নাম ছোট"), info.errors["name"])
        assertEquals(listOf("সংখ্যা হতে হবে"), info.errors["sort_order"])
    }

    @Test
    fun `blank or non-json body yields empty info`() {
        assertEquals(ApiErrorInfo(message = null), ApiErrorMapper.parse(null))
        assertEquals(ApiErrorInfo(message = null), ApiErrorMapper.parse("   "))
        assertEquals(ApiErrorInfo(message = null), ApiErrorMapper.parse("not json"))
    }

    @Test
    fun `errorsToMessage maps backend errors`() {
        val message = ApiErrorMapper.errorsToMessage(
            mapOf("name" to listOf("নাম আবশ্যক"), "slug" to listOf("স্লাগ ইতিমধ্যে আছে")),
        )
        assertTrue(message!!.contains("name: নাম আবশ্যক"))
        assertTrue(message.contains("slug: স্লাগ ইতিমধ্যে আছে"))
    }

    @Test
    fun `errorsToMessage falls back when no errors`() {
        assertNull(ApiErrorMapper.errorsToMessage(emptyMap()))
        assertEquals("fallback", ApiErrorMapper.errorsToMessage(emptyMap(), fallback = "fallback"))
    }
}
