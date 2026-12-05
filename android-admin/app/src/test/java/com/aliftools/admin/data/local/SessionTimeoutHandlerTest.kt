package com.aliftools.admin.data.local

import android.content.Context
import com.aliftools.admin.data.repository.AdminRepository
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SessionTimeoutHandlerTest {

    private val context = mockk<Context>(relaxed = true)
    private val repository = mockk<AdminRepository>(relaxed = true)

    @Test
    fun `virtual time fires onSessionExpired after the timeout elapses`() = runTest {
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
        val handler = SessionTimeoutHandler(context, repository, scope)
        var expired = 0
        handler.onSessionExpired = { expired++ }

        handler.start()
        testScheduler.advanceTimeBy(SESSION_TIMEOUT_MILLIS - 1)
        testScheduler.runCurrent()
        assertEquals(0, expired)

        testScheduler.advanceTimeBy(1)
        testScheduler.runCurrent()
        assertEquals(1, expired)

        handler.stop()
        scope.cancel()
    }

    @Test
    fun `stop cancels the pending timeout`() = runTest {
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
        val handler = SessionTimeoutHandler(context, repository, scope)
        var expired = 0
        handler.onSessionExpired = { expired++ }

        handler.start()
        handler.stop()
        testScheduler.advanceTimeBy(SESSION_TIMEOUT_MILLIS + 1_000)
        testScheduler.runCurrent()
        assertEquals(0, expired)

        scope.cancel()
    }

    @Test
    fun `stop before any start is a safe no-op`() = runTest {
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
        val handler = SessionTimeoutHandler(context, repository, scope)
        var expired = 0
        handler.onSessionExpired = { expired++ }

        handler.stop()
        testScheduler.advanceTimeBy(SESSION_TIMEOUT_MILLIS + 1_000)
        testScheduler.runCurrent()
        assertEquals(0, expired)

        scope.cancel()
    }

    @Test
    fun `reset restarts the timer and reports activity`() = runTest {
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
        val handler = SessionTimeoutHandler(context, repository, scope)
        var expired = 0
        var activity = 0
        handler.onSessionExpired = { expired++ }
        handler.onActivity = { activity++ }

        handler.start()
        assertEquals(1, activity) // start() -> reset() reports activity

        testScheduler.advanceTimeBy(SESSION_TIMEOUT_MILLIS - 100)
        testScheduler.runCurrent()
        assertEquals(0, expired)

        handler.reset()
        assertEquals(2, activity)

        // The original deadline no longer applies after reset.
        testScheduler.advanceTimeBy(SESSION_TIMEOUT_MILLIS - 100)
        testScheduler.runCurrent()
        assertEquals(0, expired)

        testScheduler.advanceTimeBy(200)
        testScheduler.runCurrent()
        assertEquals(1, expired)

        handler.stop()
        scope.cancel()
    }

    @Test
    fun `reset after expiry can start a fresh timer`() = runTest {
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
        val handler = SessionTimeoutHandler(context, repository, scope)
        var expired = 0
        handler.onSessionExpired = { expired++ }

        handler.start()
        testScheduler.advanceTimeBy(SESSION_TIMEOUT_MILLIS + 1)
        testScheduler.runCurrent()
        assertEquals(1, expired)

        handler.reset()
        testScheduler.advanceTimeBy(SESSION_TIMEOUT_MILLIS - 1)
        testScheduler.runCurrent()
        assertEquals(1, expired)

        testScheduler.advanceTimeBy(1)
        testScheduler.runCurrent()
        assertEquals(2, expired)

        handler.stop()
        scope.cancel()
    }

    @Test
    fun `callbacks fire only when set`() = runTest {
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
        val handler = SessionTimeoutHandler(context, repository, scope)
        var expired = 0
        var activity = 0
        handler.onSessionExpired = { expired++ }
        handler.onActivity = { activity++ }

        handler.reset()
        testScheduler.advanceTimeBy(SESSION_TIMEOUT_MILLIS + 1)
        testScheduler.runCurrent()

        assertEquals(1, activity)
        assertEquals(1, expired)

        handler.stop()
        scope.cancel()
    }

    @Test
    fun `defaults are no-op`() = runTest {
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
        val handler = SessionTimeoutHandler(context, repository, scope)
        // onSessionExpired / onActivity left at their no-op defaults.

        handler.start()
        testScheduler.advanceTimeBy(SESSION_TIMEOUT_MILLIS + 1)
        testScheduler.runCurrent()
        handler.reset()
        testScheduler.advanceTimeBy(SESSION_TIMEOUT_MILLIS + 1)
        testScheduler.runCurrent()
        handler.stop()

        scope.cancel()
    }

    @Test
    fun `default session timeout is fifteen minutes`() {
        assertEquals(15 * 60 * 1000L, SESSION_TIMEOUT_MILLIS)
    }
}
