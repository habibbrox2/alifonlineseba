package com.aliftools.admin.data.local

import android.app.Activity
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.Job

class SessionTimeoutHandler {

    private const val SESSION_TIMEOUT_MILLIS: Long = 15 * 60 * 1000 // 15 minutes
    private const val CHECK_INTERVAL_MILLIS: Long = 30_000 // 30 seconds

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
        activity?.runOnUiThread {
            val intent = Intent(activity, com.aliftools.admin.ui.screens.login.LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            activity?.startActivity(intent)
            activity?.finish()
        }
    }
}