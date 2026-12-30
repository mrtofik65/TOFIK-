package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

private const val TAG = "TofikAccessibility"

enum class ScrollDirection {
    DOWN,
    UP,
    LEFT,
    RIGHT
}

enum class SystemNavAction {
    BACK,
    HOME,
    RECENTS,
    NOTIFICATIONS,
    QUICK_SETTINGS
}

sealed interface ScreenActionResult {
    data class Success(val speech: String) : ScreenActionResult
    data class Failure(val speech: String) : ScreenActionResult
    data object ServiceDisabled : ScreenActionResult
}

object AccessibilityBridge {
    private var serviceRef: WeakReference<TofikAccessibilityService>? = null

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    fun attach(service: TofikAccessibilityService) {
        serviceRef = WeakReference(service)
        _isConnected.value = true
    }

    fun detach() {
        serviceRef = null
        _isConnected.value = false
    }

    fun isServiceEnabledInSettings(context: Context): Boolean {
        val enabledServices = runCatching {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
        }.getOrNull().orEmpty()
        val expected = "${context.packageName}/${TofikAccessibilityService::class.java.canonicalName}"
        val shortExpected = "${context.packageName}/.service.TofikAccessibilityService"
        return enabledServices.contains(expected, ignoreCase = true) ||
            enabledServices.contains(shortExpected, ignoreCase = true) ||
            _isConnected.value
    }

    fun openAccessibilitySettings(context: Context) {
        runCatching {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun performScroll(direction: ScrollDirection): ScreenActionResult {
        val service = serviceRef?.get() ?: return ScreenActionResult.ServiceDisabled
        return service.scrollScreen(direction)
    }

    fun tapByText(target: String): ScreenActionResult {
        val service = serviceRef?.get() ?: return ScreenActionResult.ServiceDisabled
        return service.tapNodeByText(target)
    }

    fun typeText(text: String): ScreenActionResult {
        val service = serviceRef?.get() ?: return ScreenActionResult.ServiceDisabled
        return service.typeIntoFocusedNode(text)
    }

    fun navigate(action: SystemNavAction): ScreenActionResult {
        val service = serviceRef?.get() ?: return ScreenActionResult.ServiceDisabled
        return service.executeGlobalNav(action)
    }
}

class TofikAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        AccessibilityBridge.attach(this)
        Log.d(TAG, "TOFIK AI Accessibility Service connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Privacy guarantee: screen events are never stored, logged, or uploaded.
    }

    override fun onInterrupt() {
        Log.w(TAG, "Accessibility Service interrupted")
    }

    override fun onUnbind(intent: Intent?): Boolean {
        AccessibilityBridge.detach()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        AccessibilityBridge.detach()
        super.onDestroy()
    }

    fun executeGlobalNav(action: SystemNavAction): ScreenActionResult {
        val globalAction = when (action) {
            SystemNavAction.BACK -> GLOBAL_ACTION_BACK
            SystemNavAction.HOME -> GLOBAL_ACTION_HOME
            SystemNavAction.RECENTS -> GLOBAL_ACTION_RECENTS
            SystemNavAction.NOTIFICATIONS -> GLOBAL_ACTION_NOTIFICATIONS
            SystemNavAction.QUICK_SETTINGS -> GLOBAL_ACTION_QUICK_SETTINGS
        }
        val ok = performGlobalAction(globalAction)
        return if (ok) {
            val speech = when (action) {
                SystemNavAction.BACK -> "पीछे जा रही हूँ।"
                SystemNavAction.HOME -> "होम स्क्रीन खोल रही हूँ।"
                SystemNavAction.RECENTS -> "रीसेंट ऐप्स दिखा रही हूँ।"
                SystemNavAction.NOTIFICATIONS -> "नोटिफिकेशन पैनल खोल रही हूँ।"
                SystemNavAction.QUICK_SETTINGS -> "क्विक सेटिंग्स खोल रही हूँ।"
            }
            ScreenActionResult.Success(speech)
        } else {
            ScreenActionResult.Failure("यह नेविगेशन एक्शन अभी उपलब्ध नहीं हो सका।")
        }
    }

    fun scrollScreen(direction: ScrollDirection): ScreenActionResult {
        val metrics = resources.displayMetrics
        val w = metrics.widthPixels.toFloat().coerceAtLeast(100f)
        val h = metrics.heightPixels.toFloat().coerceAtLeast(100f)

        val path = Path().apply {
            when (direction) {
                ScrollDirection.DOWN -> {
                    moveTo(w * 0.5f, h * 0.74f)
                    lineTo(w * 0.5f, h * 0.26f)
                }
                ScrollDirection.UP -> {
                    moveTo(w * 0.5f, h * 0.28f)
                    lineTo(w * 0.5f, h * 0.76f)
                }
                ScrollDirection.RIGHT -> {
                    moveTo(w * 0.80f, h * 0.5f)
                    lineTo(w * 0.20f, h * 0.5f)
                }
                ScrollDirection.LEFT -> {
                    moveTo(w * 0.20f, h * 0.5f)
                    lineTo(w * 0.80f, h * 0.5f)
                }
            }
        }

        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 320L))
            .build()

        val dispatched = dispatchGesture(gesture, null, null)
        return if (dispatched) {
            val speech = when (direction) {
                ScrollDirection.DOWN -> "नीचे स्क्रॉल कर दिया है।"
                ScrollDirection.UP -> "ऊपर स्क्रॉल कर दिया है।"
                ScrollDirection.RIGHT -> "दाईं ओर स्क्रॉल कर दिया है।"
                ScrollDirection.LEFT -> "बाईं ओर स्क्रॉल कर दिया है।"
            }
            ScreenActionResult.Success(speech)
        } else {
            ScreenActionResult.Failure("स्क्रॉल करने में समस्या आई।")
        }
    }

    fun tapNodeByText(rawTarget: String): ScreenActionResult {
        val query = rawTarget.trim().lowercase()
        if (query.isEmpty()) {
            return ScreenActionResult.Failure("कृपया बताएं किस बटन पर टैप करना है।")
        }

        val roots = collectActiveRoots()
        if (roots.isEmpty()) {
            return ScreenActionResult.Failure("स्क्रीन अभी पढ़ी नहीं जा सकी।")
        }

        var bestNode: AccessibilityNodeInfo? = null
        var bestScore = 0

        for (root in roots) {
            searchBestNode(root, query) { node, score ->
                if (score > bestScore) {
                    bestScore = score
                    bestNode = node
                }
            }
        }

        val targetNode = bestNode
            ?: return ScreenActionResult.Failure("स्क्रीन पर \"$rawTarget\" नहीं मिला।")

        // 1. Try direct ACTION_CLICK on node or closest clickable parent
        val clickable = findClickableAncestor(targetNode)
        if (clickable != null && clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return ScreenActionResult.Success("\"$rawTarget\" पर टैप कर दिया है।")
        }

        // 2. Fallback: dispatch tap gesture at node's screen center bounds
        val rect = Rect()
        targetNode.getBoundsInScreen(rect)
        if (!rect.isEmpty) {
            val cx = rect.exactCenterX().coerceAtLeast(1f)
            val cy = rect.exactCenterY().coerceAtLeast(1f)
            val path = Path().apply { moveTo(cx, cy) }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0L, 60L))
                .build()
            if (dispatchGesture(gesture, null, null)) {
                return ScreenActionResult.Success("\"$rawTarget\" पर टैप कर दिया है।")
            }
        }

        return ScreenActionResult.Failure("\"$rawTarget\" पर टैप नहीं हो सका।")
    }

    fun typeIntoFocusedNode(text: String): ScreenActionResult {
        if (text.isBlank()) {
            return ScreenActionResult.Failure("टाइप करने के लिए कोई टेक्स्ट नहीं मिला।")
        }

        val root = rootInActiveWindow ?: return ScreenActionResult.Failure("कोई सक्रिय विंडो नहीं मिली।")
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        val editable = if (focused != null && focused.isEditable) {
            focused
        } else {
            findFirstEditableNode(root)
        }

        if (editable == null) {
            return ScreenActionResult.Failure("स्क्रीन पर कोई टाइप करने वाला बॉक्स नहीं मिला। पहले किसी टेक्स्ट बॉक्स पर टैप करें।")
        }

        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val ok = editable.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        return if (ok) {
            ScreenActionResult.Success("\"$text\" टाइप कर दिया है।")
        } else {
            ScreenActionResult.Failure("इस बॉक्स में टेक्स्ट टाइप नहीं हो सका।")
        }
    }

    private fun collectActiveRoots(): List<AccessibilityNodeInfo> {
        val result = mutableListOf<AccessibilityNodeInfo>()
        runCatching {
            windows?.forEach { win ->
                win.root?.let { result.add(it) }
            }
        }
        if (result.isEmpty()) {
            rootInActiveWindow?.let { result.add(it) }
        }
        return result
    }

    private fun searchBestNode(
        node: AccessibilityNodeInfo?,
        query: String,
        onMatch: (AccessibilityNodeInfo, Int) -> Unit
    ) {
        if (node == null) return
        val text = node.text?.toString().orEmpty().trim().lowercase()
        val desc = node.contentDescription?.toString().orEmpty().trim().lowercase()

        val score = maxOf(scoreLabel(text, query), scoreLabel(desc, query))
        if (score > 0 && node.isVisibleToUser) {
            val bonus = if (node.isClickable) 15 else 0
            onMatch(node, score + bonus)
        }

        for (i in 0 until node.childCount) {
            searchBestNode(node.getChild(i), query, onMatch)
        }
    }

    private fun scoreLabel(label: String, query: String): Int {
        if (label.isEmpty()) return 0
        return when {
            label == query -> 100
            label.startsWith(query) -> 85
            label.contains(query) -> 70
            query.contains(label) && label.length >= 3 -> 50
            else -> 0
        }
    }

    private fun findClickableAncestor(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth < 5) {
            if (current.isClickable) return current
            current = current.parent
            depth++
        }
        return null
    }

    private fun findFirstEditableNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isEditable && node.isVisibleToUser) return node
        for (i in 0 until node.childCount) {
            val found = findFirstEditableNode(node.getChild(i))
            if (found != null) return found
        }
        return null
    }
}
