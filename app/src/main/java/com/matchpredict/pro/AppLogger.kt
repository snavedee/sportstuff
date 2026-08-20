package com.matchpredict.pro

import android.util.Log

object AppLogger {

    // ✅ Debug logs — debug builds only
    fun d(tag: String, message: String) {
        if (BuildConfig.DEBUG) Log.d(tag, message)
    }

    // ✅ Warning logs — debug builds only
    fun w(tag: String, message: String) {
        if (BuildConfig.DEBUG) Log.w(tag, message)
    }

    // ✅ Error logs — always logged (release builds need crash visibility)
    fun e(tag: String, message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            Log.e(tag, message, throwable)
        } else {
            Log.e(tag, message)
        }
    }
}