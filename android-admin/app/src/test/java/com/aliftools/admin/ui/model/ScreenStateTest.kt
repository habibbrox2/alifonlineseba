package com.aliftools.admin.ui.model

import com.aliftools.admin.data.repository.HttpException
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException

class ScreenStateTest {

    @Test
    fun `401 maps to Unauthorized`() {
        val state = ScreenState.ofThrowable(HttpException(401, "session expired"))
        assertEquals(ScreenState.Unauthorized, state)
    }

    @Test
    fun `403 maps to Forbidden and is not retryable`() {
        val state = ScreenState.ofThrowable(HttpException(403, "forbidden"))
        assertEquals(ScreenState.Forbidden, state)
    }

    @Test
    fun `io exception maps to Offline`() {
        assertEquals(ScreenState.Offline, ScreenState.ofThrowable(IOException("no network")))
        assertEquals(ScreenState.Offline, ScreenState.ofThrowable(SocketTimeoutException("timeout")))
    }

    @Test
    fun `other http error maps to Error with message`() {
        val state = ScreenState.ofThrowable(HttpException(500, "server boom"))
        assertTrue(state is ScreenState.Error)
        assertEquals("server boom", (state as ScreenState.Error).message)
    }

    @Test
    fun `null and blank message use fallback`() {
        assertEquals(ScreenState.Error("fallback"), ScreenState.ofThrowable(RuntimeException("  "), fallbackMessage = "fallback"))
        assertEquals(ScreenState.Error("fallback"), ScreenState.ofThrowable(null, fallbackMessage = "fallback"))
    }

    @Test
    fun `retrofit 401 maps to Unauthorized`() {
        val state = ScreenState.ofThrowable(retrofitHttp(401))
        assertEquals(ScreenState.Unauthorized, state)
    }

    @Test
    fun `retrofit 403 maps to Forbidden`() {
        val state = ScreenState.ofThrowable(retrofitHttp(403))
        assertEquals(ScreenState.Forbidden, state)
    }

    @Test
    fun `retrofit other http error maps to Error`() {
        val state = ScreenState.ofThrowable(retrofitHttp(500))
        assertTrue(state is ScreenState.Error)
    }

    @Test
    fun `app HttpException still maps 401 and 403`() {
        assertEquals(ScreenState.Unauthorized, ScreenState.ofThrowable(HttpException(401, "x")))
        assertEquals(ScreenState.Forbidden, ScreenState.ofThrowable(HttpException(403, "x")))
    }

    private fun retrofitHttp(code: Int): retrofit2.HttpException =
        retrofit2.HttpException(retrofit2.Response.error<Any>(code, "".toResponseBody(null)))

    @Test
    fun `empty state carries message and action`() {
        val state = ScreenState.Empty(message = "কোনো ডেটা পাওয়া যায়নি", actionLabel = "আবার চেষ্টা করুন")
        assertEquals("কোনো ডেটা পাওয়া যায়নি", state.message)
        assertEquals("আবার চেষ্টা করুন", state.actionLabel)
    }
}
