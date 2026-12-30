package com.example.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.assistant.ActionResult
import com.example.assistant.CommandParser
import com.example.assistant.DeviceActionExecutor
import com.example.assistant.ResolvedContact
import com.example.assistant.SettingsSection
import com.example.assistant.TofikVoiceEngine
import com.example.assistant.TorchController
import com.example.assistant.VoiceCommand
import com.example.assistant.VoiceOption
import com.example.data.ai.TofikAiRepository
import com.example.data.local.AssistantSettings
import com.example.data.local.ConversationMessageEntity
import com.example.data.local.ConversationRepository
import com.example.data.local.LanguageMode
import com.example.data.local.MessageSender
import com.example.data.local.SettingsRepository
import com.example.data.local.TofikDatabase
import com.example.service.TofikWakeWordService
import com.example.service.WakeWordBridge
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "TofikViewModel"

enum class OrbMode {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    AWAITING_CONFIRM,
    ERROR
}

data class PermissionStatus(
    val microphone: Boolean = false,
    val contacts: Boolean = false,
    val callPhone: Boolean = false,
    val camera: Boolean = false,
    val notifications: Boolean = true
)

sealed interface UiEvent {
    data class RequestPermission(val permission: String) : UiEvent
    data class RequestMultiplePermissions(val permissions: Array<String>) : UiEvent
    data class ShowMessage(val text: String) : UiEvent
}

data class TofikUiState(
    val orbMode: OrbMode = OrbMode.IDLE,
    val rmsLevel: Float = 0f,
    val statusHeadline: String = "Tap karke bolein",
    val statusSubtitle: String = "Hindi ya English mein kuch bhi poochhein",
    val liveTranscript: String = "",
    val latestAssistantText: String = "",
    val latestAssistantTag: String = "READY",
    val isStreaming: Boolean = false,
    val errorMessage: String? = null,
    val pendingCall: ResolvedContact? = null,
    val pendingCallTargetName: String? = null,
    val isTorchOn: Boolean = false,
    val hasFlash: Boolean = true,
    val isWakeWordRunning: Boolean = false,
    val activeVoiceLabel: String = "Hindi Female (Auto)",
    val availableVoices: List<VoiceOption> = emptyList(),
    val isSpeechAvailable: Boolean = true,
    val permissions: PermissionStatus = PermissionStatus(),
    val settings: AssistantSettings = AssistantSettings()
)

class TofikViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val database = TofikDatabase.getInstance(appContext)
    private val conversationRepository = ConversationRepository(database.conversationDao())
    private val settingsRepository = SettingsRepository(appContext)
    private val aiRepository = TofikAiRepository()
    private val deviceExecutor = DeviceActionExecutor(appContext)
    private val torchController = TorchController(appContext)

    private var activeAiJob: Job? = null
    private var shouldAutoListenAfterTts = false
    private var pendingContactLookupAfterPermission: String? = null

    private val _uiState = MutableStateFlow(TofikUiState())
    val uiState: StateFlow<TofikUiState> = _uiState.asStateFlow()

    val historyMessages: StateFlow<List<ConversationMessageEntity>> =
        conversationRepository.messages.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val voiceEngine = TofikVoiceEngine(
        context = appContext,
        onPartialResult = { partial ->
            _uiState.value = _uiState.value.copy(
                liveTranscript = partial,
                statusHeadline = "Sun raha hoon...",
                orbMode = OrbMode.LISTENING
            )
        },
        onFinalResult = { transcript ->
            _uiState.value = _uiState.value.copy(liveTranscript = transcript)
            TofikWakeWordService.resume(appContext)
            processUserInput(transcript)
        },
        onRmsChanged = { rms ->
            _uiState.value = _uiState.value.copy(rmsLevel = rms)
        },
        onListeningStateChanged = { listening ->
            if (listening) {
                _uiState.value = _uiState.value.copy(
                    orbMode = OrbMode.LISTENING,
                    statusHeadline = "Sun raha hoon...",
                    statusSubtitle = if (_uiState.value.pendingCall != null) {
                        "\"Haan\" ya \"Nahi\" bolein"
                    } else {
                        "\"Hey Tofik\" ya apna sawal bolein"
                    },
                    errorMessage = null
                )
            } else if (_uiState.value.orbMode == OrbMode.LISTENING) {
                _uiState.value = _uiState.value.copy(
                    orbMode = if (_uiState.value.pendingCall != null) OrbMode.AWAITING_CONFIRM else OrbMode.IDLE,
                    rmsLevel = 0f,
                    statusHeadline = if (_uiState.value.pendingCall != null) {
                        "Kya main call kar doon?"
                    } else {
                        "Tap karke bolein"
                    }
                )
                TofikWakeWordService.resume(appContext)
            }
        },
        onSpeechError = { message ->
            TofikWakeWordService.resume(appContext)
            val awaitingCall = _uiState.value.pendingCall != null
            _uiState.value = _uiState.value.copy(
                orbMode = if (awaitingCall) OrbMode.AWAITING_CONFIRM else OrbMode.IDLE,
                rmsLevel = 0f,
                statusHeadline = if (awaitingCall) "Kya main call kar doon?" else "Tap karke bolein",
                statusSubtitle = message
            )
        },
        onTtsStart = {
            _uiState.value = _uiState.value.copy(
                orbMode = if (_uiState.value.pendingCall != null) OrbMode.AWAITING_CONFIRM else OrbMode.SPEAKING,
                statusHeadline = if (_uiState.value.pendingCall != null) "Kya main call kar doon?" else "Bol rahi hoon..."
            )
        },
        onTtsComplete = {
            val resumeListening = shouldAutoListenAfterTts
            shouldAutoListenAfterTts = false
            val awaitingCall = _uiState.value.pendingCall != null
            _uiState.value = _uiState.value.copy(
                orbMode = if (awaitingCall) OrbMode.AWAITING_CONFIRM else OrbMode.IDLE,
                statusHeadline = if (awaitingCall) "Kya main call kar doon?" else "Tap karke bolein",
                statusSubtitle = if (awaitingCall) {
                    "Call karne ke liye Haan bolein ya Confirm tap karein"
                } else {
                    "Hindi ya English mein kuch bhi poochhein"
                }
            )
            if (resumeListening && _uiState.value.permissions.microphone) {
                viewModelScope.launch {
                    delay(300L)
                    startVoiceListeningInternal()
                }
            } else {
                TofikWakeWordService.resume(appContext)
            }
        }
    )

    init {
        refreshPermissions()

        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                _uiState.value = _uiState.value.copy(settings = settings)
                voiceEngine.updateTtsConfig(
                    voiceName = settings.selectedVoiceName,
                    rate = settings.speechRate,
                    pitch = settings.speechPitch
                )
            }
        }

        viewModelScope.launch {
            torchController.isTorchOn.collect { on ->
                _uiState.value = _uiState.value.copy(isTorchOn = on)
            }
        }

        viewModelScope.launch {
            torchController.hasFlash.collect { has ->
                _uiState.value = _uiState.value.copy(hasFlash = has)
            }
        }

        viewModelScope.launch {
            voiceEngine.availableVoices.collect { voices ->
                _uiState.value = _uiState.value.copy(availableVoices = voices)
            }
        }

        viewModelScope.launch {
            voiceEngine.activeVoiceLabel.collect { label ->
                _uiState.value = _uiState.value.copy(activeVoiceLabel = label)
            }
        }

        viewModelScope.launch {
            voiceEngine.isSpeechRecognitionAvailable.collect { available ->
                _uiState.value = _uiState.value.copy(isSpeechAvailable = available)
            }
        }

        viewModelScope.launch {
            WakeWordBridge.isRunning.collect { running ->
                _uiState.value = _uiState.value.copy(isWakeWordRunning = running)
            }
        }

        viewModelScope.launch {
            WakeWordBridge.wakeEvents.collect { trailingCommand ->
                handleWakeWordTrigger(trailingCommand)
            }
        }
    }

    fun refreshPermissions() {
        val notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            isGranted(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }
        val status = PermissionStatus(
            microphone = isGranted(Manifest.permission.RECORD_AUDIO),
            contacts = isGranted(Manifest.permission.READ_CONTACTS),
            callPhone = isGranted(Manifest.permission.CALL_PHONE),
            camera = isGranted(Manifest.permission.CAMERA),
            notifications = notificationsGranted
        )
        _uiState.value = _uiState.value.copy(permissions = status)
    }

    fun onPermissionResult(permission: String, granted: Boolean) {
        refreshPermissions()
        when {
            permission == Manifest.permission.RECORD_AUDIO && granted -> {
                _events.tryEmit(UiEvent.ShowMessage("Microphone permission enabled."))
                startVoiceListeningInternal()
            }
            permission == Manifest.permission.READ_CONTACTS && granted -> {
                val pendingName = pendingContactLookupAfterPermission
                pendingContactLookupAfterPermission = null
                if (!pendingName.isNullOrBlank()) {
                    handleCallCommand(pendingName)
                }
            }
            permission == Manifest.permission.READ_CONTACTS && !granted -> {
                pendingContactLookupAfterPermission = null
                emitAssistantReply(
                    "Contacts permission ke bina naam se number nahi dhoondh sakti. Aap seedha number bolkar call kar sakte hain.",
                    tag = "CALL"
                )
            }
            permission == Manifest.permission.POST_NOTIFICATIONS && granted && _uiState.value.settings.wakeWordEnabled -> {
                startWakeWordServiceIfPermitted()
            }
        }
    }

    private fun isGranted(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED
    }

    fun handleWakeWordTrigger(trailingCommand: String) {
        if (trailingCommand.isNotBlank()) {
            processUserInput(trailingCommand)
        } else {
            emitAssistantReply(
                "Ji, main sun rahi hoon. Bataiye kya madad karoon?",
                tag = "WAKE",
                autoListenAfter = true
            )
        }
    }

    fun onMicButtonPressed() {
        when (_uiState.value.orbMode) {
            OrbMode.LISTENING -> {
                voiceEngine.stopListening()
                TofikWakeWordService.resume(appContext)
            }
            OrbMode.SPEAKING -> {
                shouldAutoListenAfterTts = false
                voiceEngine.stopSpeaking()
                _uiState.value = _uiState.value.copy(
                    orbMode = OrbMode.IDLE,
                    statusHeadline = "Tap karke bolein"
                )
                TofikWakeWordService.resume(appContext)
            }
            OrbMode.THINKING -> {
                activeAiJob?.cancel()
                _uiState.value = _uiState.value.copy(
                    orbMode = OrbMode.IDLE,
                    isStreaming = false,
                    statusHeadline = "Tap karke bolein",
                    statusSubtitle = "Request rok di gayi"
                )
            }
            else -> {
                refreshPermissions()
                if (!_uiState.value.permissions.microphone) {
                    _events.tryEmit(UiEvent.RequestPermission(Manifest.permission.RECORD_AUDIO))
                    return
                }
                startVoiceListeningInternal()
            }
        }
    }

    private fun startVoiceListeningInternal() {
        TofikWakeWordService.pause(appContext)
        _uiState.value = _uiState.value.copy(
            liveTranscript = "",
            errorMessage = null
        )
        voiceEngine.startListening(_uiState.value.settings.languageMode)
    }

    fun stopAllAudio() {
        shouldAutoListenAfterTts = false
        voiceEngine.stopSpeaking()
        voiceEngine.cancelListening()
        _uiState.value = _uiState.value.copy(
            orbMode = if (_uiState.value.pendingCall != null) OrbMode.AWAITING_CONFIRM else OrbMode.IDLE,
            statusHeadline = if (_uiState.value.pendingCall != null) "Kya main call kar doon?" else "Tap karke bolein"
        )
        TofikWakeWordService.resume(appContext)
    }

    fun replayLatestReply() {
        val text = _uiState.value.latestAssistantText
        if (text.isNotBlank()) {
            shouldAutoListenAfterTts = false
            voiceEngine.speak(text)
        }
    }

    fun speakMessage(text: String) {
        shouldAutoListenAfterTts = false
        voiceEngine.speak(text)
    }

    fun processUserInput(rawInput: String) {
        val cleaned = rawInput.trim()
        if (cleaned.isEmpty()) return

        activeAiJob?.cancel()
        val awaitingCall = _uiState.value.pendingCall != null
        val command = CommandParser.parse(cleaned, awaitingCallConfirmation = awaitingCall)

        viewModelScope.launch {
            conversationRepository.addMessage(MessageSender.USER, cleaned, tag = tagForCommand(command))
        }

        val preferHindi = _uiState.value.settings.languageMode != LanguageMode.ENGLISH

        when (command) {
            VoiceCommand.WakeOnly -> {
                emitAssistantReply(
                    "Ji, main TOFIK AI hoon. Bataiye, kya karoon?",
                    tag = "WAKE",
                    autoListenAfter = true
                )
            }
            VoiceCommand.ConfirmYes -> confirmPendingCall()
            VoiceCommand.ConfirmNo -> cancelPendingCall()
            VoiceCommand.OpenYouTube -> {
                val res = deviceExecutor.openYouTube()
                handleActionResult(res)
            }
            is VoiceCommand.SearchYouTube -> {
                val res = deviceExecutor.searchYouTube(command.query)
                handleActionResult(res)
            }
            VoiceCommand.OpenWhatsApp -> {
                val res = deviceExecutor.openWhatsApp()
                handleActionResult(res)
            }
            VoiceCommand.TorchOn -> {
                val res = torchController.setTorch(true)
                handleActionResult(res)
            }
            VoiceCommand.TorchOff -> {
                val res = torchController.setTorch(false)
                handleActionResult(res)
            }
            is VoiceCommand.OpenSettings -> {
                val res = deviceExecutor.openSettings(command.section)
                handleActionResult(res)
            }
            VoiceCommand.TellTime -> {
                emitAssistantReply(deviceExecutor.getCurrentTimeSpeech(preferHindi), tag = "TIME")
            }
            VoiceCommand.TellDate -> {
                emitAssistantReply(deviceExecutor.getCurrentDateSpeech(preferHindi), tag = "DATE")
            }
            is VoiceCommand.CallContact -> {
                handleCallCommand(command.target)
            }
            is VoiceCommand.AiQuery -> {
                askAi(command.text)
            }
        }
    }

    private fun handleCallCommand(target: String) {
        val isPhoneDigits = target.replace(Regex("[^0-9+]"), "").length >= 6
        if (!isPhoneDigits && !_uiState.value.permissions.contacts) {
            pendingContactLookupAfterPermission = target
            emitAssistantReply(
                "\"$target\" ka number dhoondhne ke liye kripya Contacts permission dein.",
                tag = "CALL"
            )
            _events.tryEmit(UiEvent.RequestPermission(Manifest.permission.READ_CONTACTS))
            return
        }

        val resolved = deviceExecutor.findContact(target)
        if (resolved == null) {
            emitAssistantReply(
                "Contacts mein \"$target\" naam ka koi number nahi mila. Kripya sahi naam ya number bolein.",
                tag = "CALL"
            )
            return
        }

        _uiState.value = _uiState.value.copy(
            pendingCall = resolved,
            pendingCallTargetName = target,
            orbMode = OrbMode.AWAITING_CONFIRM,
            statusHeadline = "Kya main call kar doon?",
            statusSubtitle = "${resolved.displayName} • ${resolved.phoneNumber}"
        )

        emitAssistantReply(
            "${resolved.displayName} ko call karne ke liye number mil gaya hai. Kya main call kar doon?",
            tag = "CALL",
            autoListenAfter = true,
            preserveConfirmMode = true
        )
    }

    fun confirmPendingCall() {
        val contact = _uiState.value.pendingCall ?: return
        _uiState.value = _uiState.value.copy(
            pendingCall = null,
            pendingCallTargetName = null
        )
        val result = deviceExecutor.executeConfirmedCall(contact)
        handleActionResult(result)
    }

    fun cancelPendingCall() {
        if (_uiState.value.pendingCall == null) return
        _uiState.value = _uiState.value.copy(
            pendingCall = null,
            pendingCallTargetName = null,
            orbMode = OrbMode.IDLE,
            statusHeadline = "Tap karke bolein",
            statusSubtitle = "Call cancel kar di gayi"
        )
        emitAssistantReply("Theek hai, call cancel kar di gayi hai.", tag = "CALL")
    }

    fun toggleTorch() {
        val target = !_uiState.value.isTorchOn
        val res = torchController.setTorch(target)
        handleActionResult(res)
    }

    fun openBatteryOptimizationSettings() {
        deviceExecutor.openBatteryOptimizationSettings()
    }

    fun openAppInfoSettings() {
        deviceExecutor.openSettings(SettingsSection.APP_INFO)
    }

    private fun handleActionResult(result: ActionResult) {
        when (result) {
            is ActionResult.Success -> {
                emitAssistantReply(result.speech, tag = result.tag)
            }
            is ActionResult.Failure -> {
                emitAssistantReply(result.speech, tag = result.tag, isError = true)
            }
            is ActionResult.NeedsPermission -> {
                emitAssistantReply(result.speech, tag = "PERMISSION")
                _events.tryEmit(UiEvent.RequestPermission(result.permission))
            }
        }
    }

    private fun askAi(prompt: String) {
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                orbMode = OrbMode.THINKING,
                isStreaming = true,
                statusHeadline = "Soch rahi hoon...",
                statusSubtitle = "AI se jawab aa raha hai",
                errorMessage = null,
                latestAssistantTag = "AI"
            )
            try {
                val recent = conversationRepository.getRecentMessages(limit = 10)
                    .dropLastWhile { it.sender == MessageSender.USER.name && it.text == prompt }
                val reply = aiRepository.streamReply(
                    userPrompt = prompt,
                    recentHistory = recent,
                    languageMode = _uiState.value.settings.languageMode,
                    onPartialText = { partial ->
                        _uiState.value = _uiState.value.copy(
                            latestAssistantText = partial,
                            latestAssistantTag = "AI",
                            statusHeadline = "Jawab mil raha hai...",
                            isStreaming = true
                        )
                    }
                )
                if (reply.isNotBlank()) {
                    _uiState.value = _uiState.value.copy(isStreaming = false)
                    emitAssistantReply(
                        text = reply,
                        tag = "AI",
                        autoListenAfter = _uiState.value.settings.continuousConversation
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        isStreaming = false,
                        orbMode = OrbMode.ERROR,
                        errorMessage = "AI ne khali jawab bheja. Kripya dubara poochhein.",
                        statusHeadline = "Jawab nahi mila"
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI request timed out", e)
                val msg = "Internet slow hone ke karan jawab mein zyada samay lag gaya. Kripya dubara try karein."
                showAiError(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI error", e)
                val msg = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "AI se connect nahi ho saka. Internet connection check karein."
                showAiError(msg)
            }
        }
    }

    private fun showAiError(message: String) {
        viewModelScope.launch {
            conversationRepository.addMessage(MessageSender.ASSISTANT, message, tag = "ERROR")
        }
        _uiState.value = _uiState.value.copy(
            orbMode = OrbMode.ERROR,
            isStreaming = false,
            errorMessage = message,
            latestAssistantText = message,
            latestAssistantTag = "ERROR",
            statusHeadline = "Connection issue",
            statusSubtitle = message
        )
    }

    private fun emitAssistantReply(
        text: String,
        tag: String,
        isError: Boolean = false,
        autoListenAfter: Boolean = false,
        preserveConfirmMode: Boolean = false
    ) {
        viewModelScope.launch {
            conversationRepository.addMessage(MessageSender.ASSISTANT, text, tag = tag)
        }
        _uiState.value = _uiState.value.copy(
            latestAssistantText = text,
            latestAssistantTag = tag,
            isStreaming = false,
            errorMessage = if (isError) text else null,
            orbMode = when {
                preserveConfirmMode -> OrbMode.AWAITING_CONFIRM
                isError -> OrbMode.ERROR
                else -> OrbMode.IDLE
            },
            statusSubtitle = if (preserveConfirmMode) _uiState.value.statusSubtitle else text.take(80)
        )

        if (_uiState.value.settings.autoSpeakReplies && !isError) {
            shouldAutoListenAfterTts = autoListenAfter
            voiceEngine.speak(text)
        } else if (autoListenAfter && _uiState.value.permissions.microphone) {
            viewModelScope.launch {
                delay(300L)
                startVoiceListeningInternal()
            }
        }
    }

    private fun tagForCommand(command: VoiceCommand): String = when (command) {
        VoiceCommand.WakeOnly -> "WAKE"
        VoiceCommand.OpenYouTube, is VoiceCommand.SearchYouTube -> "YOUTUBE"
        VoiceCommand.OpenWhatsApp -> "WHATSAPP"
        is VoiceCommand.CallContact, VoiceCommand.ConfirmYes, VoiceCommand.ConfirmNo -> "CALL"
        VoiceCommand.TorchOn, VoiceCommand.TorchOff -> "TORCH"
        is VoiceCommand.OpenSettings -> "SETTINGS"
        VoiceCommand.TellTime -> "TIME"
        VoiceCommand.TellDate -> "DATE"
        is VoiceCommand.AiQuery -> "AI"
    }

    // Settings actions
    fun setLanguageMode(mode: LanguageMode) {
        viewModelScope.launch { settingsRepository.setLanguageMode(mode) }
    }

    fun setContinuousConversation(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setContinuousConversation(enabled) }
    }

    fun setAutoSpeakReplies(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoSpeakReplies(enabled) }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setWakeWordEnabled(enabled)
            if (enabled) {
                refreshPermissions()
                val missing = mutableListOf<String>()
                if (!_uiState.value.permissions.microphone) missing.add(Manifest.permission.RECORD_AUDIO)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !_uiState.value.permissions.notifications) {
                    missing.add(Manifest.permission.POST_NOTIFICATIONS)
                }
                if (missing.isNotEmpty()) {
                    _events.tryEmit(UiEvent.RequestMultiplePermissions(missing.toTypedArray()))
                } else {
                    startWakeWordServiceIfPermitted()
                }
            } else {
                TofikWakeWordService.stop(appContext)
            }
        }
    }

    private fun startWakeWordServiceIfPermitted() {
        if (isGranted(Manifest.permission.RECORD_AUDIO)) {
            TofikWakeWordService.start(appContext)
            _events.tryEmit(UiEvent.ShowMessage("\"Hey Tofik\" background listener started."))
        }
    }

    fun selectVoice(voiceName: String) {
        viewModelScope.launch {
            settingsRepository.setSelectedVoiceName(voiceName)
            voiceEngine.updateTtsConfig(
                voiceName = voiceName,
                rate = _uiState.value.settings.speechRate,
                pitch = _uiState.value.settings.speechPitch
            )
            delay(150L)
            voiceEngine.speak("नमस्ते, मैं तौफीक एआई हूँ। आपकी क्या मदद करूँ?")
        }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch { settingsRepository.setSpeechRate(rate) }
    }

    fun setSpeechPitch(pitch: Float) {
        viewModelScope.launch { settingsRepository.setSpeechPitch(pitch) }
    }

    fun testHindiVoice() {
        voiceEngine.speak("नमस्ते! मैं तौफीक एआई, आपकी पर्सनल वॉयस असिस्टेंट हूँ।")
    }

    fun deleteHistoryMessage(id: Long) {
        viewModelScope.launch { conversationRepository.deleteMessage(id) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            conversationRepository.clearHistory()
            _uiState.value = _uiState.value.copy(
                latestAssistantText = "",
                latestAssistantTag = "READY",
                errorMessage = null
            )
            _events.tryEmit(UiEvent.ShowMessage("Local conversation history cleared."))
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeAiJob?.cancel()
        torchController.release()
        voiceEngine.destroy()
    }
}
