package com.example.assistant

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
        return ActionResult.Failure(
            "इस फोन में व्हाट्सऐप इंस्टॉल नहीं मिला।",
            "WHATSAPP"
        )
    }

    fun openSettings(section: SettingsSection): ActionResult {
        val action = when (section) {
            SettingsSection.WIFI -> Settings.ACTION_WIFI_SETTINGS
            SettingsSection.BLUETOOTH -> Settings.ACTION_BLUETOOTH_SETTINGS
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
        // Direct phone number detection first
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
