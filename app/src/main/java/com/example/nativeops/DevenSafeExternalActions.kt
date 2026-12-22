package com.example.nativeops

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import java.net.URI

/**
 * Shared safe helpers for opening external web URLs and writing to the Android clipboard
 * with clear bilingual feedback instead of silently swallowing failures.
 */
object DevenSafeExternalActions {

    /**
     * Validates that [rawUrl] is a non-blank HTTP or HTTPS URL with a host component.
     * Uses java.net.URI so validation is consistent across JVM unit tests and Android runtime.
     */
    fun isSafeWebUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        return try {
            val parsed = URI(trimmed)
            val scheme = parsed.scheme?.lowercase()
            val host = parsed.host
            (scheme == "https" || scheme == "http") && !host.isNullOrBlank()
        } catch (e: Exception) {
            Log.w("DevenSafeActions", "Invalid web URL rejected: ${e.message}")
            false
        }
    }

    /**
     * Validates external deep-link URIs: accepts valid HTTP/HTTPS URLs and non-dangerous
     * app schemes while blocking file, content, javascript, data, and raw intent schemes.
     */
    fun isAllowedDeepLinkUri(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        return try {
            val parsed = URI(trimmed)
            val scheme = parsed.scheme?.lowercase() ?: return false
            when (scheme) {
                "http", "https" -> !parsed.host.isNullOrBlank()
                "file", "content", "javascript", "data", "intent", "android-app" -> false
                else -> scheme.matches(Regex("^[a-z][a-z0-9+.-]{1,31}$")) && trimmed.contains("://").or(scheme == "mailto" || scheme == "tel" || scheme == "geo")
            }
        } catch (e: Exception) {
            Log.w("DevenSafeActions", "Invalid external URI rejected: ${e.message}")
            false
        }
    }

    /**
     * Safely opens an HTTP/HTTPS URL via the system browser/viewer.
     * Returns true if the activity launch succeeded, or false after showing a clear toast.
     */
    fun openWebUrlSafely(
        context: Context,
        rawUrl: String,
        isPersian: Boolean
    ): Boolean {
        val trimmed = rawUrl.trim()
        if (!isSafeWebUrl(trimmed)) {
            showToast(
                context,
                if (isPersian) "نشانی لینک نامعتبر است." else "Invalid link URL."
            )
            return false
        }
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            showToast(
                context,
                if (isPersian) "برنامه‌ای برای باز کردن این لینک پیدا نشد." else "No app available to open this link."
            )
        }.isSuccess
    }

    /**
     * Safely copies plain text to the system clipboard and notifies the user on success or failure.
     */
    fun copyToClipboardSafely(
        context: Context,
        label: String,
        text: String,
        isPersian: Boolean
    ): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: throw IllegalStateException("Clipboard service unavailable")
            cm.setPrimaryClip(ClipData.newPlainText(label, text))
            showToast(
                context,
                if (isPersian) "در حافظه کپی شد." else "Copied to clipboard."
            )
        }.onFailure {
            showToast(
                context,
                if (isPersian) "کپی در حافظه انجام نشد." else "Could not copy to clipboard."
            )
        }.isSuccess
    }

    private fun showToast(context: Context, message: String) {
        runCatching {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }
}
