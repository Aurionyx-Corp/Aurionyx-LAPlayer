package com.example.ime.engine

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import kotlinx.coroutines.CoroutineScope

fun SmartClipboardManager.startMonitoring(context: Context, scope: CoroutineScope) {
    if (platformBinding == null) {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return@runCatching
            cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.let { initial ->
                if (initial.isNotBlank()) addClip(initial)
            }
            val listener = ClipboardManager.OnPrimaryClipChangedListener {
                val clip = cm.primaryClip
                val text = clip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                val isAndroidSensitive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    clip?.description?.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false) == true
                } else false
                if (text.isNotBlank()) {
                    addClip(text, fromPrivateField = isAndroidSensitive)
                }
            }
            cm.addPrimaryClipChangedListener(listener)
            platformBinding = listener
            platformCleanup = {
                runCatching { cm.removePrimaryClipChangedListener(listener) }
            }
        }
    }
    startSweepLoop(scope)
}

fun SmartClipboardManager.copyToSystemClipboard(context: Context, text: String) {
    runCatching {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText("LAPlayer", text))
    }
}
