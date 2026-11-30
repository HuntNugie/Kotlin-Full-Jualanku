package com.example.jualanku.activity.auth

import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import java.util.concurrent.TimeUnit

internal object AuthTiming {
    const val LOGIN_STARTED = "login_started_nanos"

    fun log(context: Context, stage: String, elapsedNanos: Long) {
        if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            Log.d("JualanKuAuth", "$stage: ${TimeUnit.NANOSECONDS.toMillis(elapsedNanos)} ms")
        }
    }
}
