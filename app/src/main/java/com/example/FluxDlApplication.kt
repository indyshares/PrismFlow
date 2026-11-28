package com.example

import android.app.Application
import com.example.data.db.FluxDatabase
import com.example.data.settings.SettingsRepository
import com.example.engine.DownloadQueueManager
import com.example.engine.MediaExtractorEngine
import com.example.engine.MediaStoreExporter
import com.example.engine.MemoryMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FluxDlApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: FluxDatabase
        private set

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var memoryMonitor: MemoryMonitor
        private set

    lateinit var extractorEngine: MediaExtractorEngine
        private set

    lateinit var queueManager: DownloadQueueManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = FluxDatabase.getInstance(this)
        settingsRepository = SettingsRepository(this)
        memoryMonitor = MemoryMonitor(this)
        extractorEngine = MediaExtractorEngine(this)
        val exporter = MediaStoreExporter(this)

        queueManager = DownloadQueueManager(
            context = this,
            dao = database.downloadDao(),
            settingsRepo = settingsRepository,
            memoryMonitor = memoryMonitor,
            extractorEngine = extractorEngine,
            exporter = exporter
        )

        // Warm up yt-dlp, FFmpeg, and aria2c binaries off the main thread at startup
        appScope.launch {
            extractorEngine.ensureInitialized()
        }
    }
}
