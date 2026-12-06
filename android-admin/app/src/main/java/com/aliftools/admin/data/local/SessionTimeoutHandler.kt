package com.aliftools.admin.data.local

import android.app.Activity
import android.content.Intent
import com.aliftools.admin.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class SessionTimeoutHandler {

    private var lastActivityTime: Long = 0
    private var timeoutJob: Job? = null
    private var activity: Activity? = null

    fun start(activity: Activity) {
        this.activity = activity
        lastActivityTime = System.currentTimeMillis()
        stop()
        timeoutJob = CoroutineScope(Dispatchers.Default).launch {
            while (isActive) {
                delay(CHECK_INTERVAL_MILLIS)
                val elapsed = System.currentTimeMillis() - lastActivityTime
                if (elapsed >= SESSION_TIMEOUT_MILLIS) {
                    onSessionExpired()
                    break
                }
            }
        }
    }

    fun onActivity() {
        lastActivityTime = System.currentTimeMillis()
    }

    fun onPause() {
        lastActivityTime = System.currentTimeMillis()
    }

    fun stop() {
        timeoutJob?.cancel()
        timeoutJob = null
    }

    private fun onSessionExpired() {
        val currentActivity = activity ?: return
        currentActivity.runOnUiThread {
            val intent = Intent(currentActivity, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            currentActivity.startActivity(intent)
            currentActivity.finish()
        }
    }

    private companion object {
        const val SESSION_TIMEOUT_MILLIS: Long = 15 * 60 * 1000 // 15 minutes
        const val CHECK_INTERVAL_MILLIS: Long = 30_000 // 30 seconds
    }
}