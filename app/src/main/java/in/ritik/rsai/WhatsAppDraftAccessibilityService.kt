package `in`.ritik.rsai

import android.accessibilityservice.AccessibilityService
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class WhatsAppDraftAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.packageName?.toString() != "com.whatsapp") return
        val prefs = getSharedPreferences("rs_ai_whatsapp_draft", MODE_PRIVATE)
        if (!prefs.getBoolean("pending", false)) return
        val contact = prefs.getString("contact", "").orEmpty()
        val message = prefs.getString("message", "").orEmpty()
        if (contact.isBlank() || message.isBlank()) {
            prefs.edit().putBoolean("pending", false).apply()
            return
        }
        val root = rootInActiveWindow ?: return
        when (prefs.getInt("stage", 0)) {
            0 -> {
                val search = findNode(root) {
                    val label = (it.text?.toString() + " " + it.contentDescription?.toString()).lowercase()
                    label.contains("search") || label.contains("खोज")
                }
                if (search?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) prefs.edit().putInt("stage", 1).apply()
            }
            1 -> {
                val field = findNode(root) { it.className?.toString()?.contains("EditText") == true }
                if (field != null && field.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    val args = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, contact) }
                    if (field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) prefs.edit().putInt("stage", 2).apply()
                }
            }
            2 -> {
                val result = findNode(root) { it.text?.toString()?.trim()?.equals(contact, ignoreCase = true) == true }
                if (result != null) {
                    var clickable: AccessibilityNodeInfo? = result
                    while (clickable != null && !clickable.isClickable) clickable = clickable.parent
                    if (clickable?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) prefs.edit().putInt("stage", 3).apply()
                }
            }
            3 -> {
                val field = findNode(root) {
                    val id = it.viewIdResourceName.orEmpty()
                    id.endsWith(":id/entry") || id.endsWith("/entry")
                }
                if (field != null) {
                    val args = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, message) }
                    if (field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
                        prefs.edit().putBoolean("pending", false).putInt("stage", 4).apply()
                    }
                }
            }
        }
    }

    private fun findNode(node: AccessibilityNodeInfo, matches: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        if (matches(node)) return node
        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            val found = findNode(child, matches)
            if (found != null) return found
        }
        return null
    }

    override fun onInterrupt() = Unit
}