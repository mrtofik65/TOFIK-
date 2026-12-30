package com.example.assistant

import android.Manifest
import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private const val TAG = "DeviceActionExecutor"

data class ResolvedContact(
    val displayName: String,
    val phoneNumber: String
)

sealed interface ActionResult {
    data class Success(val speech: String, val tag: String) : ActionResult
    data class Failure(val speech: String, val tag: String = "ERROR") : ActionResult
    data class NeedsPermission(val permission: String, val speech: String) : ActionResult
}

class VolumeController(context: Context) {
    private val audioManager = context.getSystemService(AudioManager::class.java)

    private val _volumePercent = MutableStateFlow(readVolumePercent())
    val volumePercent: StateFlow<Int> = _volumePercent.asStateFlow()

    private val _isMuted = MutableStateFlow(readIsMuted())
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    fun refresh() {
        _volumePercent.value = readVolumePercent()
        _isMuted.value = readIsMuted()
    }

    private fun readVolumePercent(): Int {
        val am = audioManager ?: return 0
        val current = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return ((current.toFloat() / max.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    }

    private fun readIsMuted(): Boolean {
        val am = audioManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            am.isStreamMute(AudioManager.STREAM_MUSIC) || am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0
        } else {
            am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0
        }
    }

    fun setVolumePercent(percent: Int): ActionResult {
        val am = audioManager ?: return ActionResult.Failure("Volume control उपलब्ध नहीं है।", "VOLUME")
        val clamped = percent.coerceIn(0, 100)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val targetIndex = ((clamped / 100f) * max).roundToInt().coerceIn(0, max)
        return try {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, targetIndex, AudioManager.FLAG_SHOW_UI)
            refresh()
            ActionResult.Success("मीडिया वॉल्यूम $clamped प्रतिशत कर दिया है।", "VOLUME")
        } catch (e: SecurityException) {
            Log.e(TAG, "Volume SecurityException", e)
            ActionResult.Failure("वॉल्यूम बदलने के लिए Do Not Disturb अनुमति आवश्यक है।", "VOLUME")
        }
    }

    fun adjust(action: VolumeAction): ActionResult {
        val am = audioManager ?: return ActionResult.Failure("Volume control उपलब्ध नहीं है।", "VOLUME")
        return try {
            when (action) {
                VolumeAction.UP -> {
                    am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                    refresh()
                    ActionResult.Success("वॉल्यूम बढ़ा दिया है। अभी ${_volumePercent.value} प्रतिशत है।", "VOLUME")
                }
                VolumeAction.DOWN -> {
                    am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                    refresh()
                    ActionResult.Success("वॉल्यूम कम कर दिया है। अभी ${_volumePercent.value} प्रतिशत है।", "VOLUME")
                }
                VolumeAction.MAX -> setVolumePercent(100)
                VolumeAction.MUTE -> {
                    am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                    refresh()
                    ActionResult.Success("मीडिया आवाज़ म्यूट कर दी गई है।", "VOLUME")
                }
                VolumeAction.UNMUTE -> {
                    am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
                    refresh()
                    ActionResult.Success("मीडिया आवाज़ अनम्यूट कर दी गई है।", "VOLUME")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Volume adjust error", e)
            ActionResult.Failure("वॉल्यूम बदलने में समस्या आई।", "VOLUME")
        }
    }
}

class TorchController(private val context: Context) {
    private val cameraManager = context.getSystemService(CameraManager::class.java)
    private val _isTorchOn = MutableStateFlow(false)
    val isTorchOn: StateFlow<Boolean> = _isTorchOn.asStateFlow()

    private val _hasFlash = MutableStateFlow(findFlashCameraId() != null)
    val hasFlash: StateFlow<Boolean> = _hasFlash.asStateFlow()

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == findFlashCameraId()) {
                _isTorchOn.value = enabled
            }
        }
    }

    init {
        runCatching {
            cameraManager?.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper()))
        }.onFailure {
            Log.w(TAG, "Unable to register TorchCallback", it)
        }
    }

    fun release() {
        runCatching {
            cameraManager?.unregisterTorchCallback(torchCallback)
        }
    }

    private fun findFlashCameraId(): String? {
        return runCatching {
            cameraManager?.cameraIdList?.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlashUnit = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlashUnit && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: cameraManager?.cameraIdList?.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }

    fun setTorch(enabled: Boolean): ActionResult {
        val manager = cameraManager
            ?: return ActionResult.Failure("Is device par camera manager available nahi hai.", "TORCH")
        val cameraId = findFlashCameraId()
            ?: run {
                _hasFlash.value = false
                return ActionResult.Failure("Maaf kijiye, is device mein flashlight hardware nahi mila.", "TORCH")
            }

        return try {
            manager.setTorchMode(cameraId, enabled)
            _isTorchOn.value = enabled
            if (enabled) {
                ActionResult.Success("टॉर्च चालू कर दी गई है।", "TORCH")
            } else {
                ActionResult.Success("टॉर्च बंद कर दी गई है।", "TORCH")
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "Torch SecurityException", e)
            ActionResult.NeedsPermission(
                Manifest.permission.CAMERA,
                "टॉर्च कंट्रोल के लिए कृपया कैमरा परमिशन दें।"
            )
        } catch (e: Exception) {
            Log.e(TAG, "Torch error", e)
            ActionResult.Failure(
                "टॉर्च बदलने में समस्या आई: ${e.localizedMessage ?: "unknown error"}",
                "TORCH"
            )
        }
    }
}

class DeviceActionExecutor(private val context: Context) {

    private val audioManager = context.getSystemService(AudioManager::class.java)

    fun dispatchMediaAction(action: MediaAction): ActionResult {
        val am = audioManager ?: return ActionResult.Failure("Media control उपलब्ध नहीं है।", "MUSIC")
        val keyCode = when (action) {
            MediaAction.PLAY -> KeyEvent.KEYCODE_MEDIA_PLAY
            MediaAction.PAUSE -> KeyEvent.KEYCODE_MEDIA_PAUSE
            MediaAction.PLAY_PAUSE -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            MediaAction.NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
            MediaAction.PREVIOUS -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
        }
        return try {
            val now = SystemClock.uptimeMillis()
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
            val speech = when (action) {
                MediaAction.PLAY -> "म्यूजिक चला रही हूँ।"
                MediaAction.PAUSE -> "म्यूजिक रोक दिया है।"
                MediaAction.PLAY_PAUSE -> "प्ले या पॉज कमांड भेज दी है।"
                MediaAction.NEXT -> "अगला गाना चला रही हूँ।"
                MediaAction.PREVIOUS -> "पिछला गाना चला रही हूँ।"
            }
            ActionResult.Success(speech, "MUSIC")
        } catch (e: Exception) {
            Log.e(TAG, "Media key dispatch error", e)
            ActionResult.Failure("मीडिया कंट्रोल भेजने में समस्या आई।", "MUSIC")
        }
    }

    fun openYouTubeMusic(): ActionResult {
        val pkg = "com.google.android.apps.youtube.music"
        return try {
            val launch = context.packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launch)
                ActionResult.Success("यूट्यूब म्यूजिक खोल रही हूँ।", "MUSIC")
            } else {
                val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://music.youtube.com")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(web)
                ActionResult.Success("यूट्यूब म्यूजिक ऐप नहीं मिला, ब्राउज़र में खोल रही हूँ।", "MUSIC")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open YouTube Music", e)
            ActionResult.Failure("यूट्यूब म्यूजिक खोलने में समस्या आई।", "MUSIC")
        }
    }

    fun playOnYouTubeMusic(query: String): ActionResult {
        val ytMusicPkg = "com.google.android.apps.youtube.music"
        val encoded = Uri.encode(query)

        // 1. Try native MEDIA_PLAY_FROM_SEARCH targeted at YouTube Music
        val playIntent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            putExtra(SearchManager.QUERY, query)
            setPackage(ytMusicPkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (playIntent.resolveActivity(context.packageManager) != null) {
            return runCatching {
                context.startActivity(playIntent)
                ActionResult.Success("यूट्यूब म्यूजिक पर $query चला रही हूँ।", "MUSIC")
            }.getOrElse {
                ActionResult.Failure("यूट्यूब म्यूजिक पर गाना शुरू नहीं हो सका।", "MUSIC")
            }
        }

        // 2. Fallback to YouTube Music web search or regular YouTube search
        val ytMusicWeb = Intent(Intent.ACTION_VIEW, Uri.parse("https://music.youtube.com/search?q=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(ytMusicWeb)
            ActionResult.Success("यूट्यूब म्यूजिक पर $query खोज रही हूँ।", "MUSIC")
        }.getOrElse {
            searchYouTube(query)
        }
    }

    fun openYouTube(): ActionResult {
        return try {
            val launchIntent = context.packageManager.getLaunchIntentForPackage("com.google.android.youtube")
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                ActionResult.Success("यूट्यूब खोल रही हूँ।", "YOUTUBE")
            } else {
                val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(webIntent)
                ActionResult.Success("यूट्यूब ऐप नहीं मिला, ब्राउज़र में यूट्यूब खोल रही हूँ।", "YOUTUBE")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open YouTube", e)
            ActionResult.Failure("यूट्यूब खोलने में समस्या आई।", "YOUTUBE")
        }
    }

    fun searchYouTube(query: String): ActionResult {
        val encoded = Uri.encode(query)
        val appSearchUri = Uri.parse("vnd.youtube://results?search_query=$encoded")
        val webSearchUri = Uri.parse("https://www.youtube.com/results?search_query=$encoded")

        return try {
            val searchIntent = Intent(Intent.ACTION_VIEW, appSearchUri).apply {
                setPackage("com.google.android.youtube")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (searchIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(searchIntent)
            } else {
                val fallback = Intent(Intent.ACTION_VIEW, webSearchUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
            }
            ActionResult.Success("यूट्यूब पर $query खोज रही हूँ।", "YOUTUBE")
        } catch (_: ActivityNotFoundException) {
            runCatching {
                val fallback = Intent(Intent.ACTION_VIEW, webSearchUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                ActionResult.Success("यूट्यूब पर $query खोज रही हूँ।", "YOUTUBE")
            }.getOrElse {
                ActionResult.Failure("यूट्यूब सर्च नहीं खुल सका।", "YOUTUBE")
            }
        } catch (e: Exception) {
            Log.e(TAG, "YouTube search failed", e)
            ActionResult.Failure("यूट्यूब पर सर्च करने में दिक्कत आई।", "YOUTUBE")
        }
    }

    fun openWhatsApp(): ActionResult {
        val packages = listOf("com.whatsapp", "com.whatsapp.w4b")
        for (pkg in packages) {
            val intent = context.packageManager.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                val label = if (pkg == "com.whatsapp.w4b") "व्हाट्सऐप बिज़नेस" else "व्हाट्सऐप"
                return ActionResult.Success("$label खोल रही हूँ।", "WHATSAPP")
            }
        }
        return ActionResult.Failure("इस फोन में व्हाट्सऐप इंस्टॉल नहीं मिला।", "WHATSAPP")
    }

    fun openInstalledApp(spokenName: String): ActionResult {
        val query = normalizeAppAlias(spokenName.trim())
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolveList = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }
        }.getOrDefault(emptyList())

        var bestPkg: String? = null
        var bestLabel = ""
        var bestScore = 0

        for (info in resolveList) {
            val label = info.loadLabel(pm)?.toString().orEmpty().trim()
            val pkg = info.activityInfo?.packageName.orEmpty()
            if (label.isEmpty() || pkg.isEmpty() || pkg == context.packageName) continue

            val score = scoreAppMatch(label.lowercase(), pkg.lowercase(), query)
            if (score > bestScore) {
                bestScore = score
                bestPkg = pkg
                bestLabel = label
            }
        }

        if (bestPkg != null && bestScore >= 60) {
            return try {
                val launch = pm.getLaunchIntentForPackage(bestPkg)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launch)
                    ActionResult.Success("$bestLabel खोल रही हूँ।", "APP")
                } else {
                    ActionResult.Failure("$bestLabel लॉन्च नहीं हो सका।", "APP")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed launching $bestPkg", e)
                ActionResult.Failure("$bestLabel खोलने में समस्या आई।", "APP")
            }
        }

        return ActionResult.Failure("माफ कीजिए, फोन में \"$spokenName\" ऐप नहीं मिला।", "APP")
    }

    private fun normalizeAppAlias(raw: String): String {
        val lower = raw.lowercase()
        return when {
            lower == "insta" || lower == "ig" || lower == "इंस्टा" || lower == "इंस्टाग्राम" -> "instagram"
            lower == "fb" || lower == "फेसबुक" -> "facebook"
            lower == "yt" || lower == "यूट्यूब" -> "youtube"
            lower == "yt music" -> "youtube music"
            lower == "cam" || lower == "कैमरा" -> "camera"
            lower == "calc" || lower == "कैलकुलेटर" -> "calculator"
            lower == "gal" || lower == "गैलरी" -> "gallery"
            lower == "क्रोम" -> "chrome"
            lower == "मैप्स" || lower == "map" -> "maps"
            lower == "फोटो" || lower == "फोटोज" -> "photos"
            lower == "स्पॉटिफाई" -> "spotify"
            lower == "प्ले स्टोर" -> "play store"
            lower == "पेटीएम" -> "paytm"
            lower == "फोनपे" -> "phonepe"
            lower == "जीपे" || lower == "gpay" -> "google pay"
            else -> lower
        }
    }

    private fun scoreAppMatch(label: String, pkg: String, query: String): Int {
        return when {
            label == query -> 100
            label.startsWith("$query ") || label.endsWith(" $query") -> 92
            label.startsWith(query) -> 85
            label.contains(query) -> 75
            pkg.contains(".$query") || pkg.endsWith(query) -> 68
            query.contains(label) && label.length >= 4 -> 62
            else -> 0
        }
    }

    fun openSettings(section: SettingsSection): ActionResult {
        val action = when (section) {
            SettingsSection.WIFI -> Settings.ACTION_WIFI_SETTINGS
            SettingsSection.BLUETOOTH -> Settings.ACTION_BLUETOOTH_SETTINGS
            SettingsSection.DISPLAY -> Settings.ACTION_DISPLAY_SETTINGS
            SettingsSection.SOUND -> Settings.ACTION_SOUND_SETTINGS
            SettingsSection.BATTERY -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            SettingsSection.ACCESSIBILITY -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            SettingsSection.APP_INFO -> Settings.ACTION_APPLICATION_DETAILS_SETTINGS
            SettingsSection.GENERAL -> Settings.ACTION_SETTINGS
        }
        return try {
            val intent = if (section == SettingsSection.APP_INFO) {
                Intent(action, Uri.fromParts("package", context.packageName, null))
            } else {
                Intent(action)
            }.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            val label = when (section) {
                SettingsSection.WIFI -> "वाई-फाई सेटिंग्स"
                SettingsSection.BLUETOOTH -> "ब्लूटूथ सेटिंग्स"
                SettingsSection.DISPLAY -> "डिस्प्ले सेटिंग्स"
                SettingsSection.SOUND -> "साउंड सेटिंग्स"
                SettingsSection.BATTERY -> "बैटरी सेटिंग्स"
                SettingsSection.ACCESSIBILITY -> "एक्सेसिबिलिटी सेटिंग्स"
                SettingsSection.APP_INFO -> "ऐप सेटिंग्स"
                SettingsSection.GENERAL -> "मोबाइल सेटिंग्स"
            }
            ActionResult.Success("$label खोल रही हूँ।", "SETTINGS")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open settings", e)
            ActionResult.Failure("सेटिंग्स खोलने में समस्या आई।", "SETTINGS")
        }
    }

    fun openBatteryOptimizationSettings(): ActionResult {
        return try {
            val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ActionResult.Success("बैटरी सेटिंग्स खोल रही हूँ।", "SETTINGS")
        } catch (_: Exception) {
            openSettings(SettingsSection.APP_INFO)
        }
    }

    fun findContact(rawTarget: String): ResolvedContact? {
        val digitsOnly = rawTarget.replace(Regex("[^0-9+]"), "")
        if (digitsOnly.length >= 6 && digitsOnly.count { it.isDigit() } >= 6) {
            return ResolvedContact(displayName = rawTarget.trim(), phoneNumber = digitsOnly)
        }

        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }

        val aliases = expandContactAliases(rawTarget.trim())
        val candidates = mutableListOf<Pair<Int, ResolvedContact>>()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )

        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                null
            )?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numberIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val name = if (nameIndex >= 0) cursor.getString(nameIndex).orEmpty().trim() else ""
                    val number = if (numberIndex >= 0) cursor.getString(numberIndex).orEmpty().trim() else ""
                    if (name.isEmpty() || number.isEmpty()) continue
                    val score = scoreMatch(name, aliases)
                    if (score > 0) {
                        candidates.add(score to ResolvedContact(displayName = name, phoneNumber = number))
                    }
                }
            }
        }.onFailure {
            Log.e(TAG, "Contacts query failed", it)
        }

        return candidates.maxByOrNull { it.first }?.second
    }

    private fun expandContactAliases(target: String): List<String> {
        val lower = target.lowercase()
        val aliasGroups = listOf(
            listOf("papa", "dad", "daddy", "father", "abbu", "pitaji", "पापा", "डैड", "अब्बू", "पिताजी", "बाबा"),
            listOf("mummy", "mom", "mother", "amma", "ammi", "maa", "मम्मी", "मॉम", "अम्मी", "माँ", "माताजी"),
            listOf("bhai", "bhaiya", "brother", "bro", "भाई", "भैया"),
            listOf("didi", "behen", "sister", "sis", "दीदी", "बहन"),
            listOf("chacha", "uncle", "चाचा", "अंकल"),
            listOf("dada", "grandpa", "दादा", "दादाजी"),
            listOf("dadi", "grandma", "दादी", "दादीजी")
        )
        for (group in aliasGroups) {
            if (group.any { lower == it || lower.contains(it) }) {
                return (listOf(lower) + group).distinct()
            }
        }
        return listOf(lower)
    }

    private fun scoreMatch(contactName: String, aliases: List<String>): Int {
        val lowerName = contactName.lowercase()
        var best = 0
        for (alias in aliases) {
            val score = when {
                lowerName == alias -> 100
                lowerName.startsWith("$alias ") || lowerName.endsWith(" $alias") -> 90
                lowerName.contains(alias) -> 75
                alias.contains(lowerName) && lowerName.length >= 3 -> 55
                else -> 0
            }
            if (score > best) best = score
        }
        return best
    }

    fun executeConfirmedCall(contact: ResolvedContact): ActionResult {
        val safeNumber = contact.phoneNumber.replace(Regex("[^0-9+#*]"), "")
        if (safeNumber.isEmpty()) {
            return ActionResult.Failure("सही फोन नंबर नहीं मिला।", "CALL")
        }
        val telUri = Uri.parse("tel:${Uri.encode(safeNumber)}")
        val hasCallPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        return try {
            val intent = if (hasCallPermission) {
                Intent(Intent.ACTION_CALL, telUri)
            } else {
                Intent(Intent.ACTION_DIAL, telUri)
            }.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            if (hasCallPermission) {
                ActionResult.Success("${contact.displayName} को कॉल लगा रही हूँ।", "CALL")
            } else {
                ActionResult.Success(
                    "कॉल परमिशन नहीं है, इसलिए ${contact.displayName} का नंबर डायलर में खोल दिया है।",
                    "CALL"
                )
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "ACTION_CALL denied, falling back to ACTION_DIAL", e)
            runCatching {
                val dialIntent = Intent(Intent.ACTION_DIAL, telUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(dialIntent)
                ActionResult.Success("${contact.displayName} का नंबर डायलर में खोल दिया है।", "CALL")
            }.getOrElse {
                ActionResult.Failure("डायलर खोलने में समस्या आई।", "CALL")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initiate call", e)
            ActionResult.Failure("कॉल शुरू करने में समस्या आई।", "CALL")
        }
    }

    fun getCurrentTimeSpeech(preferHindi: Boolean): String {
        val now = Date()
        return if (preferHindi) {
            val timeStr = SimpleDateFormat("hh:mm", Locale.US).format(now)
            val amPm = SimpleDateFormat("a", Locale.US).format(now)
            val period = when (amPm.uppercase()) {
                "AM" -> "सुबह/रात"
                else -> "दोपहर/शाम"
            }
            "अभी $period के $timeStr बजे हैं।"
        } else {
            val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(now)
            "The current time is $timeStr."
        }
    }

    fun getCurrentDateSpeech(preferHindi: Boolean): String {
        val now = Date()
        return if (preferHindi) {
            val hindiLocale = Locale.forLanguageTag("hi-IN")
            val day = SimpleDateFormat("EEEE", hindiLocale).format(now)
            val date = SimpleDateFormat("d MMMM yyyy", hindiLocale).format(now)
            "आज $day है, और तारीख $date है।"
        } else {
            val date = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(now)
            "Today is $date."
        }
    }
}
