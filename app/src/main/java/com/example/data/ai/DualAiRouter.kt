package com.example.data.ai

import android.util.Log
import com.example.data.local.AiEngineMode
import com.example.data.local.ConversationMessageEntity
import com.example.data.local.LanguageMode
import kotlinx.coroutines.CancellationException
import java.io.IOException

private const val TAG = "DualAiRouter"

data class AiReplyResult(
    val text: String,
    val engineTag: String, // "GROK" or "AI"
    val usedFallback: Boolean = false
)

class DualAiRouter(
    private val grokRepository: GrokAiRepository,
    private val builtInRepository: TofikAiRepository
) {
    fun isGrokConfigured(): Boolean = grokRepository.isConfigured()

    suspend fun streamReply(
        mode: AiEngineMode,
        userPrompt: String,
        recentHistory: List<ConversationMessageEntity>,
        languageMode: LanguageMode,
        onPartialText: (text: String, engineTag: String) -> Unit
    ): AiReplyResult {
        return when (mode) {
            AiEngineMode.BUILTIN_ONLY -> {
                val reply = builtInRepository.streamReply(userPrompt, recentHistory, languageMode) {
                    onPartialText(it, "AI")
                }
                AiReplyResult(text = reply, engineTag = "AI", usedFallback = false)
            }

            AiEngineMode.GROK_ONLY -> {
                if (!grokRepository.isConfigured()) {
                    throw IOException(
                        "Grok API key set nahi hai. AI Studio Secrets panel mein XAI_API_KEY add karein ya Settings mein Auto mode chunein."
                    )
                }
                val reply = grokRepository.streamReply(userPrompt, recentHistory, languageMode) {
                    onPartialText(it, "GROK")
                }
                AiReplyResult(text = reply, engineTag = "GROK", usedFallback = false)
            }

            AiEngineMode.AUTO_GROK_FIRST -> {
                if (grokRepository.isConfigured()) {
                    try {
                        val reply = grokRepository.streamReply(userPrompt, recentHistory, languageMode) {
                            onPartialText(it, "GROK")
                        }
                        if (reply.isNotBlank()) {
                            return AiReplyResult(text = reply, engineTag = "GROK", usedFallback = false)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Grok failed in AUTO mode; falling back to built-in AI", e)
                    }
                    val fallback = builtInRepository.streamReply(userPrompt, recentHistory, languageMode) {
                        onPartialText(it, "AI")
                    }
                    AiReplyResult(text = fallback, engineTag = "AI", usedFallback = true)
                } else {
                    val fallback = builtInRepository.streamReply(userPrompt, recentHistory, languageMode) {
                        onPartialText(it, "AI")
                    }
                    AiReplyResult(text = fallback, engineTag = "AI", usedFallback = true)
                }
            }
        }
    }
}
