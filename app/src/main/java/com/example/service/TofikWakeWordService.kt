package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.assistant.CommandParser
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "TofikWakeWordService"
private const val CHANNEL_ID = "tofik_wake_word_channel"
private const val NOTIFICATION_ID = 4071

object WakeWordBridge {
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _isPausedByUi = MutableStateFlow(false)
    val isPausedByUi: StateFlow<Boolean> = _isPausedByUi.asStateFlow()

    private val _wakeEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val wakeEvents: SharedFlow<String> = _wakeEvents.asSharedFlow()

    fun setRunning(running: Boolean) {
        _isRunning.value = running
    }

    fun setPausedByUi(paused: Boolean) {
        _isPausedByUi.value = paused
    }

    fun emitWakeCommand(commandText: String) {
        _wakeEvents.tryEmit(commandText)
    }
}

class TofikWakeWordService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var isStopping = false
    private var restartScheduled = false

    private val restartRunnable = Runnable {
        restartScheduled = false
        if (!isStopping && !WakeWordBridge.isPausedByUi.value) {
            beginListeningCycle()
        } else if (!isStopping) {
            scheduleRestart(1200L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelfSafely()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                WakeWordBridge.setPausedByUi(true)
                cancelRecognizer()
                return START_STICKY
            }
            ACTION_RESUME -> {
                WakeWordBridge.setPausedByUi(false)
                scheduleRestart(400L)
                return START_STICKY
            }
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "Cannot start wake-word service without RECORD_AUDIO permission")
            stopSelfSafely()
            return START_NOT_STICKY
        }

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                0
            }
            runCatching {
                startForeground(NOTIFICATION_ID, notification, fgsType)
            }.onFailure { e ->
                Log.e(TAG, "Failed to enter foreground microphone service", e)
                stopSelfSafely()
                return START_NOT_STICKY
            }
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        isStopping = false
        WakeWordBridge.setRunning(true)
        if (!WakeWordBridge.isPausedByUi.value) {
            scheduleRestart(300L)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isStopping = true
        mainHandler.removeCallbacks(restartRunnable)
        destroyRecognizer()
        WakeWordBridge.setRunning(false)
        super.onDestroy()
    }

    private fun stopSelfSafely() {
        isStopping = true
        mainHandler.removeCallbacks(restartRunnable)
        destroyRecognizer()
        WakeWordBridge.setRunning(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun scheduleRestart(delayMs: Long) {
        if (isStopping || restartScheduled) return
        restartScheduled = true
        mainHandler.postDelayed(restartRunnable, delayMs)
    }

    private fun beginListeningCycle() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Log.w(TAG, "SpeechRecognizer unavailable for wake word")
            return
        }
        if (recognizer == null) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}

                    override fun onError(error: Int) {
                        val backoff = when (error) {
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 1600L
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                                stopSelfSafely()
                                return
                            }
                            else -> 900L
                        }
                        scheduleRestart(backoff)
                    }

                    override fun onResults(results: Bundle?) {
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        handleTranscript(matches?.firstOrNull().orEmpty())
                        scheduleRestart(650L)
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull().orEmpty()
                        if (CommandParser.containsWakeWord(text)) {
                            val stripped = CommandParser.stripWakeWord(text)
                            if (stripped.length >= 4) {
                                // Let final result capture full phrase when user finishes speaking.
                                return
                            }
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 2)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1300L)
        }

        runCatching {
            recognizer?.startListening(intent)
        }.onFailure { e ->
            Log.w(TAG, "Wake-word listen cycle error", e)
            scheduleRestart(1500L)
        }
    }

    private fun handleTranscript(raw: String) {
        if (raw.isBlank() || !CommandParser.containsWakeWord(raw)) return
        val trailingCommand = CommandParser.stripWakeWord(raw)
        Log.d(TAG, "Wake word detected! command='$trailingCommand'")
        WakeWordBridge.emitWakeCommand(trailingCommand)

        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_WAKE_TRIGGERED, true)
            putExtra(EXTRA_WAKE_COMMAND, trailingCommand)
        }
        runCatching { startActivity(openIntent) }
    }

    private fun cancelRecognizer() {
        mainHandler.post {
            runCatching { recognizer?.cancel() }
        }
    }

    private fun destroyRecognizer() {
        mainHandler.post {
            runCatching {
                recognizer?.destroy()
                recognizer = null
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Hey Tofik Wake Word",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background microphone listener for Hey Tofik activation"
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, TofikWakeWordService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_tofik)
            .setContentTitle("TOFIK AI • Hey Tofik Active")
            .setContentText("Listening for \"Hey Tofik\" when Android permits")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    companion object {
        const val ACTION_START = "com.example.action.WAKE_START"
        const val ACTION_STOP = "com.example.action.WAKE_STOP"
        const val ACTION_PAUSE = "com.example.action.WAKE_PAUSE"
        const val ACTION_RESUME = "com.example.action.WAKE_RESUME"
        const val EXTRA_WAKE_TRIGGERED = "extra_wake_triggered"
        const val EXTRA_WAKE_COMMAND = "extra_wake_command"

        fun start(context: Context) {
            val intent = Intent(context, TofikWakeWordService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, TofikWakeWordService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }

        fun pause(context: Context) {
            if (!WakeWordBridge.isRunning.value) return
            val intent = Intent(context, TofikWakeWordService::class.java).apply {
                action = ACTION_PAUSE
            }
            runCatching { context.startService(intent) }
        }

        fun resume(context: Context) {
            if (!WakeWordBridge.isRunning.value) return
            val intent = Intent(context, TofikWakeWordService::class.java).apply {
                action = ACTION_RESUME
            }
            runCatching { context.startService(intent) }
        }
    }
}
