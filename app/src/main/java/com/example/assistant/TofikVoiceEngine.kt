package com.example.assistant

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.data.local.LanguageMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "TofikVoiceEngine"

data class VoiceOption(
    val name: String,
    val displayLabel: String,
    val localeTag: String,
    val isFemaleHint: Boolean
)

class TofikVoiceEngine(
    private val context: Context,
    private val onPartialResult: (String) -> Unit,
    private val onFinalResult: (String) -> Unit,
    private val onRmsChanged: (Float) -> Unit,
    private val onListeningStateChanged: (Boolean) -> Unit,
    private val onSpeechError: (String) -> Unit,
    private val onTtsStart: () -> Unit,
    private val onTtsComplete: () -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var isTtsReady = false

    private var preferredVoiceName: String = ""
    private var speechRate: Float = 0.98f
    private var speechPitch: Float = 1.05f

    private val _availableVoices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<VoiceOption>> = _availableVoices.asStateFlow()

    private val _activeVoiceLabel = MutableStateFlow("Hindi Female (Auto)")
    val activeVoiceLabel: StateFlow<String> = _activeVoiceLabel.asStateFlow()

    private val _isSpeechRecognitionAvailable = MutableStateFlow(
        SpeechRecognizer.isRecognitionAvailable(context)
    )
    val isSpeechRecognitionAvailable: StateFlow<Boolean> = _isSpeechRecognitionAvailable.asStateFlow()

    init {
        initTextToSpeech()
    }

    private fun initTextToSpeech() {
        textToSpeech = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isTtsReady = true
                loadVoices()
                applyVoicePreferences()
                textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        mainHandler.post { onTtsStart() }
                    }

                    override fun onDone(utteranceId: String?) {
                        mainHandler.post { onTtsComplete() }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        mainHandler.post { onTtsComplete() }
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        mainHandler.post { onTtsComplete() }
                    }
                })
            } else {
                Log.e(TAG, "TextToSpeech init failed with status=$status")
            }
        }
    }

    private fun loadVoices() {
        val tts = textToSpeech ?: return
        val voices = runCatching { tts.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        val filtered = voices
            .filter { voice ->
                val lang = voice.locale.language.lowercase()
                lang == "hi" || (lang == "en" && voice.locale.country.equals("IN", ignoreCase = true))
            }
            .sortedWith(
                compareByDescending<Voice> { it.locale.language.equals("hi", ignoreCase = true) }
                    .thenByDescending { isLikelyFemaleVoice(it) }
                    .thenBy { it.isNetworkConnectionRequired }
            )

        val options = filtered.mapIndexed { idx, voice ->
            val female = isLikelyFemaleVoice(voice)
            val langName = if (voice.locale.language == "hi") "Hindi" else "English (IN)"
            val gender = if (female) "Female" else "Voice"
            val mode = if (voice.isNetworkConnectionRequired) "HD" else "Offline"
            VoiceOption(
                name = voice.name,
                displayLabel = "$langName $gender ${idx + 1} ($mode)",
                localeTag = voice.locale.toLanguageTag(),
                isFemaleHint = female
            )
        }
        _availableVoices.value = options
    }

    private fun isLikelyFemaleVoice(voice: Voice): Boolean {
        val n = voice.name.lowercase()
        // Known Google Hindi/Indian English TTS voice naming patterns
        val femaleTokens = listOf("hia", "hie", "hid", "female", "woman", "f00", "f01", "ena", "enc", "ene")
        val maleTokens = listOf("hib", "hic", "male", "man", "m00", "m01", "enb", "end")
        if (femaleTokens.any { n.contains(it) }) return true
        if (maleTokens.any { n.contains(it) }) return false
        return false
    }

    fun updateTtsConfig(voiceName: String, rate: Float, pitch: Float) {
        preferredVoiceName = voiceName
        speechRate = rate.coerceIn(0.6f, 1.6f)
        speechPitch = pitch.coerceIn(0.7f, 1.4f)
        if (isTtsReady) {
            applyVoicePreferences()
        }
    }

    private fun applyVoicePreferences() {
        val tts = textToSpeech ?: return
        tts.setSpeechRate(speechRate)
        tts.setPitch(speechPitch)

        val voices = runCatching { tts.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        val selected = if (preferredVoiceName.isNotBlank()) {
            voices.firstOrNull { it.name == preferredVoiceName }
        } else {
            null
        }

        val chosenVoice = selected
            ?: voices.firstOrNull {
                it.locale.language.equals("hi", ignoreCase = true) && isLikelyFemaleVoice(it) && !it.isNetworkConnectionRequired
            }
            ?: voices.firstOrNull {
                it.locale.language.equals("hi", ignoreCase = true) && isLikelyFemaleVoice(it)
            }
            ?: voices.firstOrNull {
                it.locale.language.equals("hi", ignoreCase = true)
            }
            ?: voices.firstOrNull {
                it.locale.language.equals("en", ignoreCase = true) &&
                    it.locale.country.equals("IN", ignoreCase = true) &&
                    isLikelyFemaleVoice(it)
            }

        if (chosenVoice != null) {
            tts.voice = chosenVoice
            val matchingOption = _availableVoices.value.firstOrNull { it.name == chosenVoice.name }
            _activeVoiceLabel.value = matchingOption?.displayLabel
                ?: "${chosenVoice.locale.displayLanguage} (${if (isLikelyFemaleVoice(chosenVoice)) "Female" else "Default"})"
        } else {
            val hindiLocale = Locale.forLanguageTag("hi-IN")
            val result = tts.setLanguage(hindiLocale)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(Locale.forLanguageTag("en-IN"))
                _activeVoiceLabel.value = "English (IN) Default"
            } else {
                _activeVoiceLabel.value = "Hindi (hi-IN)"
            }
        }
    }

    fun speak(text: String) {
        if (!isTtsReady || text.isBlank()) {
            onTtsComplete()
            return
        }
        val tts = textToSpeech ?: return
        applyVoicePreferences()
        val hasDevanagari = text.any { it in '\u0900'..'\u097F' }
        if (!hasDevanagari && preferredVoiceName.isBlank()) {
            // Keep female Hindi voice for Hinglish or switch gently for pure English
            val isMostlyEnglish = text.count { it in 'a'..'z' || it in 'A'..'Z' } > text.length / 2
            if (isMostlyEnglish) {
                val enVoice = runCatching {
                    tts.voices?.firstOrNull {
                        it.locale.language == "en" && it.locale.country == "IN" && isLikelyFemaleVoice(it)
                    }
                }.getOrNull()
                if (enVoice != null) tts.voice = enVoice
            }
        }
        val utteranceId = UUID.randomUUID().toString()
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun stopSpeaking() {
        runCatching { textToSpeech?.stop() }
    }

    fun startListening(languageMode: LanguageMode) {
        mainHandler.post {
            stopSpeaking()
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                _isSpeechRecognitionAvailable.value = false
                onSpeechError("Is device par speech recognition service available nahi hai. Kripya neeche type karke puchein.")
                return@post
            }
            _isSpeechRecognitionAvailable.value = true

            ensureRecognizer()
            val localeTag = when (languageMode) {
                LanguageMode.HINDI, LanguageMode.AUTO -> "hi-IN"
                LanguageMode.ENGLISH -> "en-IN"
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
            }
            runCatching {
                speechRecognizer?.startListening(intent)
                onListeningStateChanged(true)
            }.onFailure { e ->
                Log.e(TAG, "Failed to start listening", e)
                onListeningStateChanged(false)
                onSpeechError("Microphone start nahi ho saka.")
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            runCatching { speechRecognizer?.stopListening() }
            onListeningStateChanged(false)
            onRmsChanged(0f)
        }
    }

    fun cancelListening() {
        mainHandler.post {
            runCatching { speechRecognizer?.cancel() }
            onListeningStateChanged(false)
            onRmsChanged(0f)
        }
    }

    private fun ensureRecognizer() {
        if (speechRecognizer != null) return
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    onListeningStateChanged(true)
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    onRmsChanged(normalized)
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    onListeningStateChanged(false)
                    onRmsChanged(0f)
                }

                override fun onError(error: Int) {
                    onListeningStateChanged(false)
                    onRmsChanged(0f)
                    val message = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "Kuch sunai nahi diya, dubara bolein."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Awaaz nahi mili, mic par tap karke bolein."
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording mein samasya aayi."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Internet connection check karein."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Microphone permission zaroori hai."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                            "Voice engine busy hai, ek second baad try karein."
                        SpeechRecognizer.ERROR_CLIENT -> ""
                        else -> "Voice recognition error ($error)."
                    }
                    if (message.isNotEmpty()) {
                        onSpeechError(message)
                    }
                }

                override fun onResults(results: Bundle?) {
                    onListeningStateChanged(false)
                    onRmsChanged(0f)
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull().orEmpty().trim()
                    if (best.isNotEmpty()) {
                        onFinalResult(best)
                    } else {
                        onSpeechError("Awaaz samajh nahi aayi, dubara try karein.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull().orEmpty().trim()
                    if (best.isNotEmpty()) {
                        onPartialResult(best)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
    }

    fun destroy() {
        mainHandler.post {
            runCatching {
                speechRecognizer?.destroy()
                speechRecognizer = null
            }
            runCatching {
                textToSpeech?.stop()
                textToSpeech?.shutdown()
                textToSpeech = null
            }
        }
    }
}
