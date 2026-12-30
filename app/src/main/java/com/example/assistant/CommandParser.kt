package com.example.assistant

import com.example.service.ScrollDirection
import com.example.service.SystemNavAction

sealed interface VoiceCommand {
    data object WakeOnly : VoiceCommand
    data object OpenYouTube : VoiceCommand
    data class SearchYouTube(val query: String) : VoiceCommand
    data object OpenYouTubeMusic : VoiceCommand
    data class PlayYouTubeMusic(val query: String) : VoiceCommand
    data class MediaControl(val action: MediaAction) : VoiceCommand
    data object OpenWhatsApp : VoiceCommand
    data class OpenApp(val appName: String) : VoiceCommand
    data class CallContact(val target: String) : VoiceCommand
    data object ConfirmYes : VoiceCommand
    data object ConfirmNo : VoiceCommand
    data object TorchOn : VoiceCommand
    data object TorchOff : VoiceCommand
    data class AdjustVolume(val action: VolumeAction) : VoiceCommand
    data class SetVolumePercent(val percent: Int) : VoiceCommand
    data class ScrollScreen(val direction: ScrollDirection) : VoiceCommand
    data class SystemNavigate(val action: SystemNavAction) : VoiceCommand
    data class TapScreenText(val label: String) : VoiceCommand
    data class TypeScreenText(val text: String) : VoiceCommand
    data class OpenSettings(val section: SettingsSection = SettingsSection.GENERAL) : VoiceCommand
    data object TellTime : VoiceCommand
    data object TellDate : VoiceCommand
    data class AiQuery(val text: String) : VoiceCommand
}

enum class MediaAction {
    PLAY,
    PAUSE,
    PLAY_PAUSE,
    NEXT,
    PREVIOUS
}

enum class VolumeAction {
    UP,
    DOWN,
    MUTE,
    UNMUTE,
    MAX
}

enum class SettingsSection {
    GENERAL,
    WIFI,
    BLUETOOTH,
    DISPLAY,
    SOUND,
    BATTERY,
    ACCESSIBILITY,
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

    private val SENSITIVE_TAP_KEYWORDS = listOf(
        "send", "pay", "payment", "buy", "purchase", "order", "delete", "remove",
        "uninstall", "transfer", "confirm payment", "checkout", "place order", "unsubscribe",
        "भेजें", "सेंड", "भुगतान", "पे", "खरीदें", "हटाएं", "डिलीट", "ट्रांसफर", "ऑर्डर"
    )

    fun isSensitiveTapLabel(label: String): Boolean {
        val lower = label.lowercase().trim()
        return SENSITIVE_TAP_KEYWORDS.any { keyword ->
            lower == keyword || lower.contains(keyword)
        }
    }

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

    fun parse(rawInput: String, awaitingConfirmation: Boolean = false): VoiceCommand {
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

        // 1. Active safety confirmation (call or sensitive screen tap)
        if (awaitingConfirmation) {
            if (isConfirmYes(lower)) return VoiceCommand.ConfirmYes
            if (isConfirmNo(lower)) return VoiceCommand.ConfirmNo
        }

        // 2. Torch / Flashlight ON & OFF
        if (isTorchOffCommand(lower)) return VoiceCommand.TorchOff
        if (isTorchOnCommand(lower)) return VoiceCommand.TorchOn

        // 3. Volume controls
        parseVolumeCommand(lower)?.let { return it }

        // 4. Screen Control via Accessibility Service (navigation, scroll, type, tap)
        parseSystemNavigation(lower)?.let { return it }
        parseScrollCommand(lower)?.let { return it }
        parseTypeCommand(text)?.let { return it }
        parseTapCommand(text)?.let { return it }

        // 5. Time & Date
        if (isTimeCommand(lower)) return VoiceCommand.TellTime
        if (isDateCommand(lower)) return VoiceCommand.TellDate

        // 6. Media transport controls (play, pause, next, previous)
        parseMediaControl(lower)?.let { return it }

        // 7. System Settings
        parseSettingsCommand(lower)?.let { return it }

        // 8. YouTube Music (must precede generic YouTube check!)
        parseYouTubeMusicCommand(text, lower)?.let { return it }

        // 9. WhatsApp
        if (isWhatsAppCommand(lower)) return VoiceCommand.OpenWhatsApp

        // 10. YouTube Open or Search / Play Video/Song
        parseYouTubeCommand(text, lower)?.let { return it }

        // 11. Phone Calling (always routed through confirmation)
        parseCallCommand(text, lower)?.let { return it }

        // 12. Open ANY installed app by voice name ("Instagram kholo", "open Camera", etc.)
        parseGenericOpenApp(text)?.let { return it }

        // 13. Fallback -> Dual AI Router (Grok AI primary / built-in fallback)
        return VoiceCommand.AiQuery(text)
    }

    private fun isConfirmYes(lower: String): Boolean {
        val yesPhrases = listOf(
            "haan", "han", "ha", "haa", "yes", "yeah", "yep", "ok", "okay", "sure",
            "call karo", "call kar do", "laga do", "lagao", "kar do", "haan kar do",
            "haan call karo", "haan laga do", "tap karo", "bilkul", "confirm", "do it", "go ahead",
            "हाँ", "हां", "हा", "जी", "जी हाँ", "कॉल करो", "लगा दो", "कर दो", "हाँ कर दो", "हाँ कॉल करो", "टैप करो"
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

    private fun parseVolumeCommand(lower: String): VoiceCommand? {
        val hasVolumeWord = lower.containsAny(
            "volume", "awaaz", "awaz", "sound", "वॉल्यूम", "आवाज़", "आवाज", "साउंड"
        )
        if (lower == "mute" || lower == "mute karo" || lower == "म्यूट करो" || lower == "म्यूट" ||
            (hasVolumeWord && lower.containsAny("mute", "band", "zero", "silent", "म्यूट", "बंद"))
        ) {
            return VoiceCommand.AdjustVolume(VolumeAction.MUTE)
        }
        if (lower == "unmute" || lower == "unmute karo" || lower == "अनम्यूट करो" ||
            (hasVolumeWord && lower.containsAny("unmute", "chalu", "wapas", "अनम्यूट"))
        ) {
            return VoiceCommand.AdjustVolume(VolumeAction.UNMUTE)
        }

        if (!hasVolumeWord) return null

        val percentMatch = Regex("(\\d{1,3})\\s*(?:%|percent|प्रतिशत)?").find(lower)
        if (percentMatch != null) {
            val value = percentMatch.groupValues[1].toIntOrNull()
            if (value != null && value in 0..100) {
                return VoiceCommand.SetVolumePercent(value)
            }
        }
        if (lower.containsAny("full", "max", "maximum", "100", "पूरा", "फुल", "मैक्स")) {
            return VoiceCommand.AdjustVolume(VolumeAction.MAX)
        }
        if (lower.containsAny("up", "badhao", "badha", "zyada", "jyada", "increase", "tez", "ऊपर", "बढ़ाओ", "बढाओ", "तेज़", "ज्यादा")) {
            return VoiceCommand.AdjustVolume(VolumeAction.UP)
        }
        if (lower.containsAny("down", "kam", "ghatao", "decrease", "low", "dheeme", "कम", "घटाओ", "नीचे", "धीमे")) {
            return VoiceCommand.AdjustVolume(VolumeAction.DOWN)
        }
        return null
    }

    private fun parseSystemNavigation(lower: String): VoiceCommand? {
        return when {
            lower.matches(Regex("^(?:go\\s+)?(?:back|peeche|piche)(?:\\s+(?:jao|chalo|karo|button))?$")) ||
                lower == "पीछे जाओ" || lower == "बैक" || lower == "बैक जाओ" ->
                VoiceCommand.SystemNavigate(SystemNavAction.BACK)

            lower.matches(Regex("^(?:go\\s+)?(?:home)(?:\\s+(?:jao|screen|chalo|button))?$")) ||
                lower == "होम जाओ" || lower == "होम स्क्रीन" || lower == "होम" ->
                VoiceCommand.SystemNavigate(SystemNavAction.HOME)

            lower.containsAny("recent apps", "recents", "recent screen", "रीसेंट ऐप्स", "रीसेंट") ->
                VoiceCommand.SystemNavigate(SystemNavAction.RECENTS)

            lower.containsAny("open notifications", "show notifications", "notification kholo", "notifications kholo", "नोटिफिकेशन खोलो") ->
                VoiceCommand.SystemNavigate(SystemNavAction.NOTIFICATIONS)

            lower.containsAny("quick settings", "control center", "क्विक सेटिंग्स") ->
                VoiceCommand.SystemNavigate(SystemNavAction.QUICK_SETTINGS)

            else -> null
        }
    }

    private fun parseScrollCommand(lower: String): VoiceCommand? {
        val hasScroll = lower.containsAny("scroll", "swipe", "स्क्रॉल", "स्वाइप")
        if (!hasScroll) return null
        return when {
            lower.containsAny("up", "upar", "ऊपर") -> VoiceCommand.ScrollScreen(ScrollDirection.UP)
            lower.containsAny("left", "baaye", "baye", "बाईं", "बाएं") -> VoiceCommand.ScrollScreen(ScrollDirection.LEFT)
            lower.containsAny("right", "daaye", "daye", "दाईं", "दाएं") -> VoiceCommand.ScrollScreen(ScrollDirection.RIGHT)
            else -> VoiceCommand.ScrollScreen(ScrollDirection.DOWN)
        }
    }

    private fun parseTypeCommand(original: String): VoiceCommand? {
        val patterns = listOf(
            Regex("^(?:type|likho|लिखो|टाइप)\\s+(?:karo|करो)?\\s*[:\\-]?\\s*(.+)$", RegexOption.IGNORE_CASE),
            Regex("^(.+?)\\s+(?:type|likh|टाइप|लिख)\\s+(?:karo|kar\\s?do|करो|कर\\s?दो)$", RegexOption.IGNORE_CASE)
        )
        for (regex in patterns) {
            val match = regex.find(original)
            if (match != null) {
                val content = match.groupValues[1].trim().removeSurrounding("\"").removeSurrounding("'")
                if (content.isNotEmpty()) return VoiceCommand.TypeScreenText(content)
            }
        }
        return null
    }

    private fun parseTapCommand(original: String): VoiceCommand? {
        val patterns = listOf(
            Regex("^(?:tap|click|press|दबाओ|टैप|क्लिक)\\s+(?:on|par|pe|पर|पे|करो)?\\s*(.+)$", RegexOption.IGNORE_CASE),
            Regex("^(.+?)\\s+(?:par|pe|button\\s+par|पर|पे)\\s+(?:tap|click|press|टैप|क्लिक|दबाओ)(?:\\s+(?:karo|kar\\s?do|करो|कर\\s?दो))?$", RegexOption.IGNORE_CASE)
        )
        for (regex in patterns) {
            val match = regex.find(original)
            if (match != null) {
                val label = match.groupValues[1]
                    .replace(Regex("(?i)\\b(?:par|pe|on|karo|button|kar\\s?do)\\b$"), "")
                    .replace(Regex("(?:पर|पे|करो|बटन)$"), "")
                    .trim()
                if (label.isNotEmpty()) return VoiceCommand.TapScreenText(label)
            }
        }
        return null
    }

    private fun parseMediaControl(lower: String): VoiceCommand? {
        return when {
            lower.containsAny("next song", "next track", "agla gaana", "agla gana", "skip song", "अगला गाना", "नेक्स्ट सॉन्ग") ->
                VoiceCommand.MediaControl(MediaAction.NEXT)
            lower.containsAny("previous song", "previous track", "pichla gaana", "pichla gana", "पिछला गाना") ->
                VoiceCommand.MediaControl(MediaAction.PREVIOUS)
            lower.containsAny("pause music", "music pause", "gaana roko", "gana roko", "music roko", "music band", "गाना रोको", "म्यूजिक रोको", "म्यूजिक पॉज") ->
                VoiceCommand.MediaControl(MediaAction.PAUSE)
            lower.containsAny("resume music", "music play", "play music", "music chalao", "gaana resume", "म्यूजिक चलाओ") ->
                VoiceCommand.MediaControl(MediaAction.PLAY)
            lower == "pause" || lower == "stop music" || lower == "रोको" ->
                VoiceCommand.MediaControl(MediaAction.PAUSE)
            lower == "resume" || lower == "play" ->
                VoiceCommand.MediaControl(MediaAction.PLAY)
            else -> null
        }
    }

    private fun isTimeCommand(lower: String): Boolean {
        val directPhrases = listOf(
            "time batao", "time kya hai", "kya time hai", "kitne baje", "what time",
            "tell me the time", "current time", "samay batao", "waqt batao",
            "टाइम बताओ", "समय बताओ", "कितने बजे", "क्या समय", "क्या टाइम"
        )
        if (directPhrases.any { lower.contains(it) }) return true
        return lower == "time" || lower == "samay" || lower == "समय" || lower == "टाइम"
    }

    private fun isDateCommand(lower: String): Boolean {
        val directPhrases = listOf(
            "date batao", "aaj ki date", "aaj ki tarikh", "aaj kya tarikh", "aaj kaun sa din",
            "aaj kya din", "today's date", "todays date", "what is the date", "current date",
            "what date", "which day is today", "tarikh batao",
            "आज की तारीख", "तारीख बताओ", "डेट बताओ", "आज कौन सा दिन", "आज क्या तारीख", "आज की डेट"
        )
        if (directPhrases.any { lower.contains(it) }) return true
        return lower == "date" || lower == "tarikh" || lower == "तारीख" || lower == "डेट"
    }

    private fun parseSettingsCommand(lower: String): VoiceCommand? {
        val hasSettings = lower.containsAny("settings", "setting", "सेटिंग्स", "सेटिंग")
        val isOpenIntent = lower.containsAny(
            "open", "kholo", "khol", "chalu", "dikhao", "go to", "show", "खोलो", "खोल", "दिखाओ"
        )
        if (!hasSettings || (!isOpenIntent && !lower.endsWith("settings") && !lower.endsWith("सेटिंग्स"))) {
            return null
        }
        val section = when {
            lower.containsAny("wifi", "wi-fi", "वाईफाई", "वाई-फाई") -> SettingsSection.WIFI
            lower.containsAny("bluetooth", "ब्लूटूथ") -> SettingsSection.BLUETOOTH
            lower.containsAny("display", "brightness", "screen", "डिस्प्ले") -> SettingsSection.DISPLAY
            lower.containsAny("sound", "volume", "ringtone", "साउंड") -> SettingsSection.SOUND
            lower.containsAny("battery", "बैटरी") -> SettingsSection.BATTERY
            lower.containsAny("accessibility", "एक्सेसिबिलिटी") -> SettingsSection.ACCESSIBILITY
            else -> SettingsSection.GENERAL
        }
        return VoiceCommand.OpenSettings(section)
    }

    private fun isWhatsAppCommand(lower: String): Boolean {
        val hasWhatsApp = lower.containsAny(
            "whatsapp", "whats app", "what's app", "watsapp", "व्हाट्सएप", "व्हाट्सऐप", "वॉट्सऐप"
        )
        if (!hasWhatsApp) return false
        return lower.containsAny("open", "kholo", "khol", "launch", "start", "खोलो", "खोल", "चलाओ") ||
            lower == "whatsapp" || lower == "whats app" || lower == "व्हाट्सऐप" || lower == "व्हाट्सएप"
    }

    private fun parseYouTubeMusicCommand(original: String, lower: String): VoiceCommand? {
        val hasYtMusic = lower.containsAny(
            "youtube music", "yt music", "यूट्यूब म्यूजिक", "music app"
        )
        if (!hasYtMusic) return null

        val query = original
            .replace(Regex("(?i)\\b(?:youtube\\s+music|yt\\s+music|music\\s+app)\\b"), " ")
            .replace(Regex("(?:यूट्यूब\\s*म्यूजिक)"), " ")
            .replace(Regex("(?i)\\b(?:open|kholo|khol|launch|par|pe|on|in|me|mein|play|chalao|bajao|search|song|gana|gaana|please|karo)\\b"), " ")
            .replace(Regex("(?:खोलो|खोल|पर|में|पे|चलाओ|बजाओ|गाना|करो)"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        return if (query.isBlank()) {
            VoiceCommand.OpenYouTubeMusic
        } else {
            VoiceCommand.PlayYouTubeMusic(query)
        }
    }

    private fun parseYouTubeCommand(original: String, lower: String): VoiceCommand? {
        val hasYouTube = lower.containsAny("youtube", "you tube", "यूट्यूब")
        val isPlaySongOnly = lower.containsAny(
            "gana chalao", "gana bajao", "song chalao", "gaana chalao", "gaana bajao",
            "गाना चलाओ", "गाना बजाओ"
        )

        if (!hasYouTube && !isPlaySongOnly) return null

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

        val cleanQuery = extractYouTubeQuery(original)
        return if (cleanQuery.isBlank() || cleanQuery.equals("gana", ignoreCase = true) || cleanQuery == "गाना" || cleanQuery.equals("song", ignoreCase = true) || cleanQuery.equals("music", ignoreCase = true)) {
            if (isPlaySongOnly || lower.containsAny("gana", "gaana", "song", "music", "गाना", "गीत")) {
                VoiceCommand.PlayYouTubeMusic("latest hindi hit songs")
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

        if (lower.startsWith("what ") || lower.startsWith("how ") || lower.startsWith("why ") ||
            lower.contains("kya hota hai") || lower.contains("क्या होता है")
        ) {
            return null
        }

        val hindiOrder = Regex(
            pattern = "^(.+?)\\s+(?:ko|को)\\s+(?:call|phone|dial|कॉल|फोन|फ़ोन)",
            option = RegexOption.IGNORE_CASE
        ).find(original)
        if (hindiOrder != null) {
            val target = hindiOrder.groupValues[1].trim()
            if (target.isNotEmpty()) return VoiceCommand.CallContact(target)
        }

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

    private fun parseGenericOpenApp(original: String): VoiceCommand? {
        val patterns = listOf(
            Regex("^(?:open|launch|start)\\s+(?:the\\s+)?(.+?)(?:\\s+app)?$", RegexOption.IGNORE_CASE),
            Regex("^(.+?)\\s+(?:app\\s+)?(?:kholo|khol\\s?do|khol|chalu\\s+karo|open\\s+karo)$", RegexOption.IGNORE_CASE),
            Regex("^(.+?)\\s+(?:ऐप\\s+)?(?:खोलो|खोल\\s?दो|खोल|चालू\\s+करो)$")
        )
        for (regex in patterns) {
            val match = regex.find(original.trim())
            if (match != null) {
                val app = match.groupValues[1].trim()
                val lowerApp = app.lowercase()
                // Ignore sentence-like AI questions or unsupported broad phrasing
                val wordCount = app.split(Regex("\\s+")).size
                if (wordCount in 1..3 &&
                    !lowerApp.containsAny("why", "how", "what", "kyu", "kya", "kaise", "file", "door", "window", "camera flash")
                ) {
                    return VoiceCommand.OpenApp(app)
                }
            }
        }
        return null
    }

    private fun String.containsAny(vararg keywords: String): Boolean {
        return keywords.any { this.contains(it, ignoreCase = true) }
    }
}
