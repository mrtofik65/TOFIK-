package com.example.assistant

sealed interface VoiceCommand {
    data object WakeOnly : VoiceCommand
    data object OpenYouTube : VoiceCommand
    data class SearchYouTube(val query: String) : VoiceCommand
    data object OpenWhatsApp : VoiceCommand
    data class CallContact(val target: String) : VoiceCommand
    data object ConfirmYes : VoiceCommand
    data object ConfirmNo : VoiceCommand
    data object TorchOn : VoiceCommand
    data object TorchOff : VoiceCommand
    data class OpenSettings(val section: SettingsSection = SettingsSection.GENERAL) : VoiceCommand
    data object TellTime : VoiceCommand
    data object TellDate : VoiceCommand
    data class AiQuery(val text: String) : VoiceCommand
}

enum class SettingsSection {
    GENERAL,
    WIFI,
    BLUETOOTH,
    APP_INFO
}

object CommandParser {

    private val WAKE_PREFIX_REGEX = Regex(
        pattern = "^(?:hey|hi|hello|ok|okay|yo|हे|है|हेलो|नमस्ते|ओके)?\\s*(?:tofik|taufiq|tofique|toufik|tofic|topic|trophy|तौफीक|तौफ़ीक|तोफिक|तौफिक)(?:\\s+(?:ai|एआई))?[,\\s।!?:]*",
        option = RegexOption.IGNORE_CASE
    )

    private val WAKE_ANYWHERE_REGEX = Regex(
        pattern = "\\b(?:hey|hi|hello|ok|okay)\\s+(?:tofik|taufiq|tofique|toufik|tofic|topic)\\b|(?:हे|है|हेलो|ओके)\\s*(?:तौफीक|तौफ़ीक|तोफिक|तौफिक)",
        option = RegexOption.IGNORE_CASE
    )

    fun containsWakeWord(raw: String): Boolean {
        val cleaned = raw.trim()
        return WAKE_ANYWHERE_REGEX.containsMatchIn(cleaned) ||
            cleaned.equals("tofik", ignoreCase = true) ||
            cleaned.equals("taufiq", ignoreCase = true) ||
            cleaned == "तौफीक" ||
            cleaned == "तोफिक"
    }

    fun stripWakeWord(raw: String): String {
        return raw.trim().replaceFirst(WAKE_PREFIX_REGEX, "").trim()
    }

    fun parse(rawInput: String, awaitingCallConfirmation: Boolean = false): VoiceCommand {
        val normalized = rawInput.trim()
        if (normalized.isEmpty()) return VoiceCommand.WakeOnly

        val withoutWake = stripWakeWord(normalized)
        if (withoutWake.isEmpty() && containsWakeWord(normalized)) {
            return VoiceCommand.WakeOnly
        }

        val text = if (withoutWake.isNotEmpty()) withoutWake else normalized
        val lower = text.lowercase()
            .replace("।", " ")
            .replace(".", " ")
            .replace("?", " ")
            .replace(",", " ")
            .replace("!", " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        // 1. Handle active confirmation for safe calling first
        if (awaitingCallConfirmation) {
            if (isConfirmYes(lower)) return VoiceCommand.ConfirmYes
            if (isConfirmNo(lower)) return VoiceCommand.ConfirmNo
        }

        // 2. Torch / Flashlight ON & OFF
        if (isTorchOffCommand(lower)) return VoiceCommand.TorchOff
        if (isTorchOnCommand(lower)) return VoiceCommand.TorchOn

        // 3. Time & Date
        if (isTimeCommand(lower)) return VoiceCommand.TellTime
        if (isDateCommand(lower)) return VoiceCommand.TellDate

        // 4. Mobile Settings
        if (isSettingsCommand(lower)) {
            return when {
                lower.contains("wifi") || lower.contains("wi-fi") || lower.contains("वाईफाई") ->
                    VoiceCommand.OpenSettings(SettingsSection.WIFI)
                lower.contains("bluetooth") || lower.contains("ब्लूटूथ") ->
                    VoiceCommand.OpenSettings(SettingsSection.BLUETOOTH)
                else -> VoiceCommand.OpenSettings(SettingsSection.GENERAL)
            }
        }

        // 5. WhatsApp
        if (isWhatsAppCommand(lower)) return VoiceCommand.OpenWhatsApp

        // 6. YouTube Open or Search / Play Song
        parseYouTubeCommand(text, lower)?.let { return it }

        // 7. Phone Calling (Always routed through safe confirmation in ViewModel)
        parseCallCommand(text, lower)?.let { return it }

        // 8. Everything else -> Firebase AI Logic conversation!
        return VoiceCommand.AiQuery(text)
    }

    private fun isConfirmYes(lower: String): Boolean {
        val yesPhrases = listOf(
            "haan", "han", "ha", "haa", "yes", "yeah", "yep", "ok", "okay", "sure",
            "call karo", "call kar do", "laga do", "lagao", "kar do", "haan kar do",
            "haan call karo", "haan laga do", "bilkul", "confirm", "do it", "go ahead",
            "हाँ", "हां", "हा", "जी", "जी हाँ", "कॉल करो", "लगा दो", "कर दो", "हाँ कर दो", "हाँ कॉल करो"
        )
        return yesPhrases.any { phrase -> lower == phrase || lower.startsWith("$phrase ") || lower.contains("haan") || lower.contains("हाँ") }
    }

    private fun isConfirmNo(lower: String): Boolean {
        val noPhrases = listOf(
            "nahi", "nahin", "na", "no", "nope", "cancel", "stop", "ruk", "ruko",
            "mat karo", "mat lagao", "rehne do", "nahi chahiye", "band karo",
            "नहीं", "ना", "मत करो", "मत लगाओ", "रहने दो", "कैंसल", "रद्द", "रद्द करो", "रोको"
        )
        return noPhrases.any { phrase -> lower == phrase || lower.contains(phrase) }
    }

    private fun isTorchOffCommand(lower: String): Boolean {
        val hasTorchWord = lower.containsAny(
            "torch", "flashlight", "flash light", "flash", "light",
            "टॉर्च", "फ्लैश", "फ्लैशलाइट", "लाइट", "बत्ती"
        )
        val hasOffWord = lower.containsAny(
            "off", "band", "bujha", "close", "disable", "stop", "hatado", "hata",
            "बंद", "ऑफ", "बुझा"
        )
        return hasTorchWord && hasOffWord
    }

    private fun isTorchOnCommand(lower: String): Boolean {
        val hasTorchWord = lower.containsAny(
            "torch", "flashlight", "flash light", "flash", "light",
            "टॉर्च", "फ्लैश", "फ्लैशलाइट", "लाइट", "बत्ती"
        )
        val hasOnWord = lower.containsAny(
            "on", "chalu", "jala", "jalao", "open", "start", "enable", "turn on",
            "चालू", "ऑन", "जला", "जलाओ", "खोलो"
        )
        return hasTorchWord && hasOnWord
    }

    private fun isTimeCommand(lower: String): Boolean {
        val directPhrases = listOf(
            "time batao", "time kya hai", "kya time hai", "kitne baje", "what time",
            "tell me the time", "current time", "samay batao", "waqt batao",
            "टाइम बताओ", "समय बताओ", "कितने बजे", "क्या समय", "क्या टाइम"
        )
        if (directPhrases.any { lower.contains(it) }) return true
        return (lower == "time" || lower == "samay" || lower == "समय" || lower == "टाइम")
    }

    private fun isDateCommand(lower: String): Boolean {
        val directPhrases = listOf(
            "date batao", "aaj ki date", "aaj ki tarikh", "aaj kya tarikh", "aaj kaun sa din",
            "aaj kya din", "today's date", "todays date", "what is the date", "current date",
            "what date", "which day is today", "tarikh batao",
            "आज की तारीख", "तारीख बताओ", "डेट बताओ", "आज कौन सा दिन", "आज क्या तारीख", "आज की डेट"
        )
        if (directPhrases.any { lower.contains(it) }) return true
        return (lower == "date" || lower == "tarikh" || lower == "तारीख" || lower == "डेट")
    }

    private fun isSettingsCommand(lower: String): Boolean {
        val hasSettings = lower.containsAny(
            "settings", "setting", "सेटिंग्स", "सेटिंग"
        )
        val isOpenIntent = lower.containsAny(
            "open", "kholo", "khol", "chalu", "dikhao", "go to", "show",
            "खोलो", "खोल", "दिखाओ"
        )
        return hasSettings && (isOpenIntent || lower == "settings" || lower == "mobile settings" || lower == "phone settings" || lower == "सेटिंग्स")
    }

    private fun isWhatsAppCommand(lower: String): Boolean {
        val hasWhatsApp = lower.containsAny(
            "whatsapp", "whats app", "what's app", "watsapp", "व्हाट्सएप", "व्हाट्सऐप", "वॉट्सऐप"
        )
        if (!hasWhatsApp) return false
        return lower.containsAny("open", "kholo", "khol", "launch", "start", "खोलो", "खोल", "चलाओ") ||
            lower == "whatsapp" || lower == "whats app" || lower == "व्हाट्सऐप" || lower == "व्हाट्सएप"
    }

    private fun parseYouTubeCommand(original: String, lower: String): VoiceCommand? {
        val hasYouTube = lower.containsAny("youtube", "you tube", "यूट्यूब")
        val isPlaySongOnly = lower.containsAny(
            "gana chalao", "gana bajao", "song chalao", "gaana chalao", "gaana bajao",
            "गाना चलाओ", "गाना बजाओ"
        )

        if (!hasYouTube && !isPlaySongOnly) return null

        // Check if it's purely "open YouTube"
        val strippedYt = lower
            .replace("youtube", "")
            .replace("you tube", "")
            .replace("यूट्यूब", "")
            .replace("open", "")
            .replace("kholo", "")
            .replace("khol do", "")
            .replace("khol", "")
            .replace("chalu karo", "")
            .replace("launch", "")
            .replace("app", "")
            .replace("खोलो", "")
            .replace("खोल दो", "")
            .replace("खोल", "")
            .replace("चालू करो", "")
            .trim()

        if (hasYouTube && strippedYt.isEmpty()) {
            return VoiceCommand.OpenYouTube
        }

        // Check search/play phrases
        val cleanQuery = extractYouTubeQuery(original)
        return if (cleanQuery.isBlank() || cleanQuery.equals("gana", ignoreCase = true) || cleanQuery == "गाना" || cleanQuery.equals("song", ignoreCase = true) || cleanQuery.equals("music", ignoreCase = true)) {
            if (isPlaySongOnly || lower.containsAny("gana", "gaana", "song", "music", "गाना", "गीत")) {
                VoiceCommand.SearchYouTube("latest hindi hit songs")
            } else {
                VoiceCommand.OpenYouTube
            }
        } else {
            VoiceCommand.SearchYouTube(cleanQuery)
        }
    }

    private fun extractYouTubeQuery(original: String): String {
        var q = original
        val noisePatterns = listOf(
            Regex("(?i)\\b(?:on|in|par|pe|mein|me)\\s+(?:you\\s?tube)\\b"),
            Regex("(?i)\\b(?:you\\s?tube)\\s+(?:par|pe|mein|me|on|in)\\b"),
            Regex("(?:यूट्यूब)\\s*(?:पर|में|पे)"),
            Regex("(?i)\\b(?:you\\s?tube|यूट्यूब)\\b"),
            Regex("(?i)\\b(?:search|play|chalao|chala\\s?do|bajao|baja\\s?do|lagao|dikhao|find|open|kholo)\\b"),
            Regex("(?:चलाओ|चला दो|बजाओ|बजा दो|खोजो|सर्च करो|सर्च|दिखाओ|लगाओ|खोलो)"),
            Regex("(?i)\\b(?:for|me|karo|please|zara|ek|koi|video|song|gana|gaana)\\b"),
            Regex("(?:कृपया|ज़रा|जरा|गाना|गीत|करो|कर दो)")
        )
        noisePatterns.forEach { regex ->
            q = q.replace(regex, " ")
        }
        return q.replace(Regex("\\s+"), " ").trim()
    }

    private fun parseCallCommand(original: String, lower: String): VoiceCommand? {
        val hasCallIntent = lower.containsAny(
            "call", "phone lagao", "phone karo", "phone mila", "dial", "ring",
            "कॉल", "फ़ोन लगाओ", "फोन लगाओ", "फोन करो", "कॉल लगाओ", "कॉल करो", "मिलाओ"
        )
        if (!hasCallIntent) return null

        // Avoid matching general AI questions like "What is a video call?"
        if (lower.startsWith("what ") || lower.startsWith("how ") || lower.startsWith("why ") ||
            lower.contains("kya hota hai") || lower.contains("क्या होता है")
        ) {
            return null
        }

        // Pattern: "<Name> ko call lagao" / "<Name> को कॉल लगाओ"
        val hindiOrder = Regex(
            pattern = "^(.+?)\\s+(?:ko|को)\\s+(?:call|phone|dial|कॉल|फोन|फ़ोन)",
            option = RegexOption.IGNORE_CASE
        ).find(original)
        if (hindiOrder != null) {
            val target = hindiOrder.groupValues[1].trim()
            if (target.isNotEmpty()) return VoiceCommand.CallContact(target)
        }

        // Pattern: "call <Name>" / "dial <Number>" / "phone <Name>"
        val englishOrder = Regex(
            pattern = "(?:call|dial|phone|ring|कॉल|फोन|फ़ोन)\\s+(?:lagao|karo|laga\\s?do|kar\\s?do|लगाओ|करो|to|को)?\\s*(.+)$",
            option = RegexOption.IGNORE_CASE
        ).find(original)
        if (englishOrder != null) {
            val target = englishOrder.groupValues[1]
                .replace(Regex("(?i)\\b(?:ko|please|now|zara|karo|lagao|laga\\s?do|kar\\s?do)\\b"), "")
                .replace(Regex("(?:को|करो|लगाओ|लगा दो|कर दो|प्लीज|ज़रा)"), "")
                .trim()
            if (target.isNotEmpty()) return VoiceCommand.CallContact(target)
        }

        return null
    }

    private fun String.containsAny(vararg keywords: String): Boolean {
        return keywords.any { this.contains(it, ignoreCase = true) }
    }
}
