package com.example.syncrepo

import android.app.Application
import android.os.Environment
import android.util.Log
import com.couchbase.lite.CouchbaseLite
import com.couchbase.lite.FileLogSinkFactory
import com.couchbase.lite.LogLevel
import com.couchbase.lite.install

class SyncRepoApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        // Initialize Couchbase Lite
        CouchbaseLite.init(this)

        // Setup file logging to app's external Downloads folder
        val logsDir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?.absolutePath ?: filesDir.absolutePath
        val logPath = "$logsDir/couchbase-logs"

        FileLogSinkFactory.install(
            level = LogLevel.VERBOSE,
            directory = logPath,
            maxKeptFiles = 10,
            isPlainText = true
        )

        Log.i(TAG, "Couchbase Lite initialized. Logs at: $logPath")
    }

    companion object {
        private const val TAG = "SyncRepoApplication"
    }
}
