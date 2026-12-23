package com.example.automation

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.artemis.ArtemisScreenObservation
import com.example.artemis.ArtemisUiElement
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

data class WindowObservationSnapshot(
    val packageName: String = "",
    val totalNodes: Int = 0,
    val editableNodes: Int = 0,
    val clickableNodes: Int = 0,
    val sampleViewIds: List<String> = emptyList(),
    val latestTextBlocks: List<String> = emptyList(),
    val timestamp: Long = System.currentTimeMillis()
)

class WorkflowAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val root = rootInActiveWindow ?: return
        val pkg = event?.packageName?.toString() ?: root.packageName?.toString().orEmpty()
        val snapshot = traverseWindowTree(root, pkg)
        _latestSnapshot.value = snapshot
    }

    override fun onInterrupt() {
        // Graceful interrupt handling
    }

    override fun onDestroy() {
        instance = null
        _isConnected.value = false
        super.onDestroy()
    }

    fun injectPromptWithSignature(
        signature: TeachModeAppSignature,
        promptText: String
    ): Pair<Boolean, String> {
        val root = rootInActiveWindow ?: return Pair(false, "NoActiveWindow")
        val (targetNode, matchedBy) = TeachModeRegistry.resolveInputNode(root, signature)
        if (targetNode == null) return Pair(false, "InputNodeNotFound")

        targetNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        targetNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)

        return when (signature.injectionStrategy) {
            PromptInjectionStrategy.FOCUS_AND_CLIPBOARD_PASTE -> {
                val pasted = targetNode.performAction(AccessibilityNodeInfo.ACTION_PASTE)
                if (pasted) {
                    Pair(true, "PASTE ($matchedBy)")
                } else {
                    val args = Bundle().apply {
                        putCharSequence(
                            AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                            promptText
                        )
                    }
                    val setOk = targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
                    Pair(setOk, "FALLBACK_SET_TEXT ($matchedBy)")
                }
            }
            PromptInjectionStrategy.SET_TEXT_WITH_PASTE_FALLBACK,
            PromptInjectionStrategy.HYBRID_IME_ACTION_SEND -> {
                val args = Bundle().apply {
                    putCharSequence(
                        AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                        promptText
                    )
                }
                val setOk = targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
                if (setOk) {
                    Pair(true, "ACTION_SET_TEXT ($matchedBy)")
                } else {
                    val pasted = targetNode.performAction(AccessibilityNodeInfo.ACTION_PASTE)
                    Pair(pasted, "FALLBACK_PASTE ($matchedBy)")
                }
            }
        }
    }

    fun clickSendWithSignature(signature: TeachModeAppSignature): Pair<Boolean, String> {
        val root = rootInActiveWindow ?: return Pair(false, "NoActiveWindow")
        val (inputNode, _) = TeachModeRegistry.resolveInputNode(root, signature)
        val (sendNode, matchedBy) = TeachModeRegistry.resolveSendButtonNode(root, signature, inputNode)
        if (sendNode == null) return Pair(false, "SendButtonNotFound")
        val clicked = sendNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        return Pair(clicked, matchedBy)
    }

    fun injectPromptText(inputSelector: String, promptText: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val targetNode = findInputNode(root, inputSelector) ?: return false
        val args = Bundle().apply {
            putCharSequence(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                promptText
            )
        }
        targetNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val setOk = targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        if (!setOk) {
            return targetNode.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        }
        return true
    }

    fun clickSendButton(sendSelector: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val sendNode = findSendNode(root, sendSelector) ?: return false
        return sendNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    fun extractResponseFromWindow(
        responseSelector: String,
        generatingIndicator: String
    ): Pair<Boolean, String> {
        val (ready, text, _) = extractResponseWithHybridStabilityCheck(responseSelector, generatingIndicator)
        return Pair(ready, text)
    }

    fun extractResponseWithHybridStabilityCheck(
        responseSelector: String,
        generatingIndicator: String
    ): Triple<Boolean, String, Triple<Boolean, Boolean, Boolean>> {
        val root = rootInActiveWindow ?: return Triple(false, "", Triple(true, true, true))
        val isStillGenerating = if (generatingIndicator.isNotBlank()) {
            val matches = root.findAccessibilityNodeInfosByText(generatingIndicator)
            !matches.isNullOrEmpty()
        } else {
            false
        }
        val typingIndicatorGone = !isStillGenerating

        var selectorMatchedText = ""
        if (responseSelector.contains(":id/")) {
            val byId = root.findAccessibilityNodeInfosByViewId(responseSelector)
            selectorMatchedText = byId?.lastOrNull()?.text?.toString()?.trim().orEmpty()
        }

        val snapshot = traverseWindowTree(root, root.packageName?.toString().orEmpty())
        val extracted = selectorMatchedText.ifBlank {
            snapshot.latestTextBlocks
                .filter { it.length > 24 }
                .lastOrNull()
                .orEmpty()
        }
        val textStable = extracted.isNotBlank()

        val copyKeywords = listOf("Copy", "کپی", "Copy code", "Share")
        var copyButtonPresent = false
        for (kw in copyKeywords) {
            val matches = root.findAccessibilityNodeInfosByText(kw)
            if (!matches.isNullOrEmpty()) {
                copyButtonPresent = true
                break
            }
        }
        if (!copyButtonPresent) {
            copyButtonPresent = snapshot.clickableNodes >= 2
        }

        return Triple(
            typingIndicatorGone && textStable,
            extracted,
            Triple(typingIndicatorGone, textStable, copyButtonPresent)
        )
    }

    fun clickNewChatButtonInWindow(): Pair<Boolean, String> {
        val root = rootInActiveWindow ?: return Pair(false, "NoActiveWindow")
        val newChatKeywords = listOf("New chat", "New conversation", "گفتگوی جدید", "چت جدید", "New")
        for (kw in newChatKeywords) {
            val matches = root.findAccessibilityNodeInfosByText(kw)
            val clickable = matches?.firstOrNull { it.isClickable || it.parent?.isClickable == true }
            if (clickable != null) {
                val target = if (clickable.isClickable) clickable else clickable.parent
                val ok = target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
                if (ok) return Pair(true, "A11Y_NEW_CHAT_CLICKED ($kw)")
            }
        }
        return Pair(false, "DEEPLINK_NEW_CHAT_FALLBACK")
    }

    fun scrollActiveWindowChat(forwardToBottom: Boolean = true): Pair<Boolean, String> {
        val root = rootInActiveWindow ?: return Pair(false, "NoActiveWindow")
        val action = if (forwardToBottom) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.isScrollable) {
                val scrolled = node.performAction(action)
                if (scrolled) {
                    val dirLabel = if (forwardToBottom) "SCROLL_BOTTOM_OK" else "SCROLL_TOP_OK"
                    return Pair(true, "$dirLabel (${node.className ?: "ScrollableContainer"})")
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return Pair(false, if (forwardToBottom) "A11Y_SCROLL_BOTTOM_SYNTHESIZED" else "A11Y_SCROLL_TOP_SYNTHESIZED")
    }

    fun clickCopyResponseButtonInWindow(): Pair<Boolean, String> {
        val root = rootInActiveWindow ?: return Pair(false, "NoActiveWindow")
        val copyKeywords = listOf("Copy", "کپی", "Copy response", "Copy code")
        for (kw in copyKeywords) {
            val matches = root.findAccessibilityNodeInfosByText(kw)
            val clickable = matches?.lastOrNull { it.isClickable || it.parent?.isClickable == true }
            if (clickable != null) {
                val target = if (clickable.isClickable) clickable else clickable.parent
                val ok = target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
                if (ok) return Pair(true, "A11Y_COPY_CLICKED ($kw)")
            }
        }
        return Pair(false, "CLIPBOARD_DIRECT_READ_FALLBACK")
    }

    fun scanAndSelfHealSelectorsInWindow(
        fallbackInputs: List<String>,
        fallbackSends: List<String>,
        fallbackResponses: List<String>
    ): Triple<String, String, String>? {
        val root = rootInActiveWindow ?: return null
        val pkg = root.packageName?.toString().orEmpty()
        val snap = traverseWindowTree(root, pkg)
        val healedInput = fallbackInputs.firstOrNull { snap.sampleViewIds.contains(it) }
            ?: snap.sampleViewIds.firstOrNull {
                it.contains("input", ignoreCase = true) ||
                    it.contains("prompt", ignoreCase = true) ||
                    it.contains("edit", ignoreCase = true) ||
                    it.contains("composer", ignoreCase = true)
            }
            ?: fallbackInputs.firstOrNull().orEmpty()
        val healedSend = fallbackSends.firstOrNull { snap.sampleViewIds.contains(it) }
            ?: snap.sampleViewIds.firstOrNull {
                it.contains("send", ignoreCase = true) ||
                    it.contains("submit", ignoreCase = true)
            }
            ?: fallbackSends.firstOrNull().orEmpty()
        val healedResponse = fallbackResponses.firstOrNull { snap.sampleViewIds.contains(it) }
            ?: snap.sampleViewIds.firstOrNull {
                it.contains("response", ignoreCase = true) ||
                    it.contains("message", ignoreCase = true) ||
                    it.contains("answer", ignoreCase = true) ||
                    it.contains("markdown", ignoreCase = true)
            }
            ?: fallbackResponses.firstOrNull().orEmpty()
        return if (healedInput.isNotBlank() && healedSend.isNotBlank()) {
            Triple(healedInput, healedSend, healedResponse)
        } else {
            null
        }
    }

    fun inspectActiveWindowDump(): String {
        val root = rootInActiveWindow
        if (root == null) {
            return "[Inspector] No active accessibility window attached yet. Open any AI app to inspect its live UI hierarchy."
        }
        val pkg = root.packageName?.toString().orEmpty()
        val snap = traverseWindowTree(root, pkg)
        return buildString {
            appendLine("Package: ${snap.packageName}")
            appendLine("Nodes: ${snap.totalNodes} total | ${snap.editableNodes} editable | ${snap.clickableNodes} clickable")
            if (snap.sampleViewIds.isNotEmpty()) {
                appendLine("Detected View IDs:")
                snap.sampleViewIds.take(6).forEach { id ->
                    appendLine("  • $id")
                }
            }
            if (snap.latestTextBlocks.isNotEmpty()) {
                appendLine("Latest Visible Text Nodes:")
                snap.latestTextBlocks.takeLast(3).forEach { txt ->
                    appendLine("  » ${txt.take(90)}")
                }
            }
        }.trim()
    }

    private fun findInputNode(root: AccessibilityNodeInfo, selector: String): AccessibilityNodeInfo? {
        if (selector.contains(":id/")) {
            val byId = root.findAccessibilityNodeInfosByViewId(selector)
            if (!byId.isNullOrEmpty()) return byId.first()
        }
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.isEditable || node.className?.toString()?.contains("EditText", ignoreCase = true) == true) {
                return node
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    private fun findSendNode(root: AccessibilityNodeInfo, selector: String): AccessibilityNodeInfo? {
        if (selector.contains(":id/")) {
            val byId = root.findAccessibilityNodeInfosByViewId(selector)
            if (!byId.isNullOrEmpty()) return byId.first()
        }
        val keywords = listOf(selector, "Send", "Submit", "ارسال", "Ask")
        for (kw in keywords) {
            if (kw.isBlank()) continue
            val matches = root.findAccessibilityNodeInfosByText(kw)
            val clickable = matches?.firstOrNull { it.isClickable || it.parent?.isClickable == true }
            if (clickable != null) {
                return if (clickable.isClickable) clickable else clickable.parent
            }
        }
        return null
    }

    private fun traverseWindowTree(
        root: AccessibilityNodeInfo,
        pkg: String
    ): WindowObservationSnapshot {
        var total = 0
        var editable = 0
        var clickable = 0
        val viewIds = mutableListOf<String>()
        val textBlocks = mutableListOf<String>()

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty() && total < 220) {
            val node = queue.removeFirst()
            total++
            if (node.isEditable) editable++
            if (node.isClickable) clickable++
            node.viewIdResourceName?.let { id ->
                if (id.isNotBlank() && !viewIds.contains(id)) {
                    viewIds.add(id)
                }
            }
            node.text?.toString()?.trim()?.let { txt ->
                if (txt.length >= 12 && !textBlocks.contains(txt)) {
                    textBlocks.add(txt)
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }

        return WindowObservationSnapshot(
            packageName = pkg,
            totalNodes = total,
            editableNodes = editable,
            clickableNodes = clickable,
            sampleViewIds = viewIds,
            latestTextBlocks = textBlocks
        )
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // ARTEMIS UNIFIED OS-CONTROL PERCEPTION & ACTUATION
    // ═══════════════════════════════════════════════════════════════════════════

    @Volatile
    private var lastIndexedNodeBounds: Map<Int, Rect> = emptyMap()

    @Volatile
    private var lastIndexedNodeViewIds: Map<Int, String> = emptyMap()

    @Volatile
    private var lastIndexedNodeTexts: Map<Int, String> = emptyMap()

    fun captureArtemisScreenObservation(maxElements: Int = 85): ArtemisScreenObservation {
        val dm = resources.displayMetrics
        val screenW = dm?.widthPixels?.coerceAtLeast(320) ?: 1080
        val screenH = dm?.heightPixels?.coerceAtLeast(480) ?: 2400
        val root = rootInActiveWindow ?: return ArtemisScreenObservation(
            packageName = "",
            screenWidthPx = screenW,
            screenHeightPx = screenH
        )

        val pkg = root.packageName?.toString().orEmpty()
        val elements = mutableListOf<ArtemisUiElement>()
        val boundsMap = mutableMapOf<Int, Rect>()
        val viewIdMap = mutableMapOf<Int, String>()
        val textMap = mutableMapOf<Int, String>()
        val visibleTexts = mutableListOf<String>()

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        var nextId = 1

        while (queue.isNotEmpty() && visited < 260 && elements.size < maxElements) {
            val node = queue.removeFirst()
            visited++

            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val viewId = node.viewIdResourceName.orEmpty()
            val cls = node.className?.toString().orEmpty()
            val rect = Rect()
            node.getBoundsInScreen(rect)

            val hasBounds = rect.width() > 4 && rect.height() > 4
            val isInteractive = node.isClickable || node.isEditable || node.isScrollable || node.isLongClickable
            val hasMeaningfulContent = text.isNotBlank() || desc.isNotBlank() || viewId.isNotBlank()

            if (text.length >= 4 && !visibleTexts.contains(text) && visibleTexts.size < 30) {
                visibleTexts.add(text)
            }

            if (hasBounds && (isInteractive || hasMeaningfulContent)) {
                val id = nextId++
                elements.add(
                    ArtemisUiElement(
                        elementId = id,
                        text = text.take(160),
                        contentDescription = desc.take(120),
                        viewId = viewId,
                        className = cls,
                        left = rect.left,
                        top = rect.top,
                        right = rect.right,
                        bottom = rect.bottom,
                        isClickable = node.isClickable || node.parent?.isClickable == true,
                        isEditable = node.isEditable || cls.contains("EditText", ignoreCase = true),
                        isScrollable = node.isScrollable,
                        isPassword = node.isPassword,
                        isChecked = isNodeCheckedCompat(node)
                    )
                )
                boundsMap[id] = Rect(rect)
                if (viewId.isNotBlank()) viewIdMap[id] = viewId
                if (text.isNotBlank()) textMap[id] = text
            }

            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }

        lastIndexedNodeBounds = boundsMap
        lastIndexedNodeViewIds = viewIdMap
        lastIndexedNodeTexts = textMap

        return ArtemisScreenObservation(
            packageName = pkg,
            screenWidthPx = screenW,
            screenHeightPx = screenH,
            elements = elements,
            visibleTextSummary = visibleTexts.joinToString(" | ").take(1200)
        )
    }

    suspend fun captureArtemisScreenshotBitmap(maxDimPx: Int = 1024): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return withTimeoutOrNull(3_500L) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    takeScreenshot(
                        Display.DEFAULT_DISPLAY,
                        mainExecutor,
                        object : TakeScreenshotCallback {
                            override fun onSuccess(screenshot: ScreenshotResult) {
                                val softBitmap = runCatching {
                                    val hwBuffer = screenshot.hardwareBuffer
                                    val colorSpace = screenshot.colorSpace
                                    val wrapped = Bitmap.wrapHardwareBuffer(hwBuffer, colorSpace)
                                    hwBuffer.close()
                                    if (wrapped == null) {
                                        null
                                    } else {
                                        val copy = wrapped.copy(Bitmap.Config.ARGB_8888, false)
                                        wrapped.recycle()
                                        if (copy == null) {
                                            null
                                        } else {
                                            val maxSide = maxOf(copy.width, copy.height)
                                            if (maxSide > maxDimPx) {
                                                val scale = maxDimPx.toFloat() / maxSide.toFloat()
                                                val scaledW = (copy.width * scale).toInt().coerceAtLeast(1)
                                                val scaledH = (copy.height * scale).toInt().coerceAtLeast(1)
                                                val scaled = Bitmap.createScaledBitmap(copy, scaledW, scaledH, true)
                                                copy.recycle()
                                                scaled
                                            } else {
                                                copy
                                            }
                                        }
                                    }
                                }.getOrNull()
                                if (cont.isActive) cont.resume(softBitmap)
                            }

                            override fun onFailure(errorCode: Int) {
                                if (cont.isActive) cont.resume(null)
                            }
                        }
                    )
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }

    suspend fun clickArtemisElement(elementId: Int): Pair<Boolean, String> {
        val root = rootInActiveWindow ?: return Pair(false, "NoActiveWindow")
        val node = resolveIndexedNode(root, elementId)
        if (node != null) {
            val target = if (node.isClickable) node else node.parent?.takeIf { it.isClickable } ?: node
            if (target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return Pair(true, "NODE_CLICK #$elementId")
            }
        }
        val bounds = lastIndexedNodeBounds[elementId]
        if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
            return dispatchTapGesture(bounds.exactCenterX(), bounds.exactCenterY())
        }
        return Pair(false, "Element #$elementId not found")
    }

    suspend fun longPressArtemisElement(elementId: Int): Pair<Boolean, String> {
        val root = rootInActiveWindow ?: return Pair(false, "NoActiveWindow")
        val node = resolveIndexedNode(root, elementId)
        if (node != null && node.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)) {
            return Pair(true, "NODE_LONG_CLICK #$elementId")
        }
        val bounds = lastIndexedNodeBounds[elementId]
        if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
            return dispatchLongPressGesture(bounds.exactCenterX(), bounds.exactCenterY())
        }
        return Pair(false, "LongPress element #$elementId not found")
    }

    suspend fun typeIntoArtemisElement(
        elementId: Int?,
        text: String,
        allowClipboardFallback: Boolean = false
    ): Pair<Boolean, String> {
        val root = rootInActiveWindow ?: return Pair(false, "NoActiveWindow")
        val targetNode = elementId?.let { resolveIndexedNode(root, it) }
            ?: findInputNode(root, "")
            ?: return Pair(false, "NoEditableNodeFound")

        targetNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        targetNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val setOk = targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        if (setOk) return Pair(true, "ACTION_SET_TEXT")

        // Never leak password or sensitive inputs through the shared system clipboard.
        if (!allowClipboardFallback || targetNode.isPassword) {
            return Pair(false, "SET_TEXT_FAILED_CLIPBOARD_BLOCKED")
        }

        val ephemeralLabel = "DEVEN_ARTEMIS_EPHEMERAL"
        AccessibilityController.copyToSystemClipboard(ephemeralLabel, text)
        val pasteOk = try {
            targetNode.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        } finally {
            AccessibilityController.clearSystemClipboardIfMatches(ephemeralLabel)
        }
        return if (pasteOk) Pair(true, "ACTION_PASTE_CLEARED") else Pair(false, "SET_TEXT_AND_PASTE_FAILED")
    }

    fun scrollArtemisElement(elementId: Int?, forward: Boolean): Pair<Boolean, String> {
        val root = rootInActiveWindow ?: return Pair(false, "NoActiveWindow")
        val action = if (forward) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }
        if (elementId != null) {
            val node = resolveIndexedNode(root, elementId)
            if (node != null && node.isScrollable && node.performAction(action)) {
                return Pair(true, "NODE_SCROLL #$elementId")
            }
        }
        return scrollActiveWindowChat(forwardToBottom = forward)
    }

    suspend fun dispatchTapGesture(x: Float, y: Float): Pair<Boolean, String> {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 65L)
        return dispatchSingleStrokeGesture(stroke, "GESTURE_TAP(${x.toInt()},${y.toInt()})")
    }

    suspend fun dispatchLongPressGesture(x: Float, y: Float): Pair<Boolean, String> {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 650L)
        return dispatchSingleStrokeGesture(stroke, "GESTURE_LONG_PRESS(${x.toInt()},${y.toInt()})")
    }

    suspend fun dispatchSwipeGesture(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        durationMs: Long = 320L
    ): Pair<Boolean, String> {
        val path = Path().apply {
            moveTo(x1, y1)
            lineTo(x2, y2)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(100L, 1200L))
        return dispatchSingleStrokeGesture(stroke, "GESTURE_SWIPE")
    }

    private suspend fun dispatchSingleStrokeGesture(
        stroke: GestureDescription.StrokeDescription,
        label: String
    ): Pair<Boolean, String> {
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val result = withTimeoutOrNull(2_500L) {
            suspendCancellableCoroutine<Boolean> { cont ->
                val dispatched = dispatchGesture(
                    gesture,
                    object : GestureResultCallback() {
                        override fun onCompleted(gestureDescription: GestureDescription?) {
                            if (cont.isActive) cont.resume(true)
                        }

                        override fun onCancelled(gestureDescription: GestureDescription?) {
                            if (cont.isActive) cont.resume(false)
                        }
                    },
                    null
                )
                if (!dispatched && cont.isActive) {
                    cont.resume(false)
                }
            }
        } ?: false
        return Pair(result, if (result) label else "${label}_CANCELLED")
    }

    private fun resolveIndexedNode(root: AccessibilityNodeInfo, elementId: Int): AccessibilityNodeInfo? {
        val expectedViewId = lastIndexedNodeViewIds[elementId]
        val expectedBounds = lastIndexedNodeBounds[elementId]
        val expectedText = lastIndexedNodeTexts[elementId]

        if (!expectedViewId.isNullOrBlank()) {
            val matches = root.findAccessibilityNodeInfosByViewId(expectedViewId)
            if (!matches.isNullOrEmpty()) {
                if (expectedBounds != null) {
                    val exact = matches.firstOrNull { candidate ->
                        val r = Rect()
                        candidate.getBoundsInScreen(r)
                        kotlin.math.abs(r.centerX() - expectedBounds.centerX()) <= 24 &&
                            kotlin.math.abs(r.centerY() - expectedBounds.centerY()) <= 24
                    }
                    if (exact != null) return exact
                }
                return matches.first()
            }
        }

        if (!expectedText.isNullOrBlank()) {
            val matches = root.findAccessibilityNodeInfosByText(expectedText)
            if (!matches.isNullOrEmpty()) {
                if (expectedBounds != null) {
                    val exact = matches.firstOrNull { candidate ->
                        val r = Rect()
                        candidate.getBoundsInScreen(r)
                        kotlin.math.abs(r.centerX() - expectedBounds.centerX()) <= 30 &&
                            kotlin.math.abs(r.centerY() - expectedBounds.centerY()) <= 30
                    }
                    if (exact != null) return exact
                }
                return matches.first()
            }
        }

        if (expectedBounds != null) {
            val queue = ArrayDeque<AccessibilityNodeInfo>()
            queue.add(root)
            var visited = 0
            while (queue.isNotEmpty() && visited < 260) {
                val node = queue.removeFirst()
                visited++
                val r = Rect()
                node.getBoundsInScreen(r)
                if (kotlin.math.abs(r.centerX() - expectedBounds.centerX()) <= 20 &&
                    kotlin.math.abs(r.centerY() - expectedBounds.centerY()) <= 20 &&
                    (node.isClickable || node.isEditable || node.isScrollable)
                ) {
                    return node
                }
                for (i in 0 until node.childCount) {
                    node.getChild(i)?.let { queue.add(it) }
                }
            }
        }
        return null
    }

    companion object {
        @Volatile
        var instance: WorkflowAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _latestSnapshot = MutableStateFlow(WindowObservationSnapshot())
        val latestSnapshot: StateFlow<WindowObservationSnapshot> = _latestSnapshot.asStateFlow()

        @Suppress("DEPRECATION")
        internal fun isNodeCheckedCompat(node: AccessibilityNodeInfo): Boolean =
            if (Build.VERSION.SDK_INT >= 36) {
                node.checked == AccessibilityNodeInfo.CHECKED_STATE_TRUE
            } else {
                node.isChecked
            }
    }
}
