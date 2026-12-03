package com.example.ime

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager

object ImeStatusHelper {

    fun componentName(context: Context): ComponentName =
        ComponentName(context, ALKeyboardService::class.java)

    fun imeId(context: Context): String = componentName(context).flattenToShortString()

    fun isImeEnabled(context: Context): Boolean {
        return try {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            val targetPackage = context.packageName
            val enabledList = imm?.enabledInputMethodList.orEmpty()
            if (enabledList.any { it.packageName == targetPackage && it.serviceName == ALKeyboardService::class.java.name }) {
                return true
            }
            val raw = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_INPUT_METHODS
            ) ?: ""
            isImeIdInEnabledList(raw, context.packageName, ALKeyboardService::class.java.name)
        } catch (_: Throwable) {
            false
        }
    }

    fun isImeDefault(context: Context): Boolean {
        return try {
            val currentDefault = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.DEFAULT_INPUT_METHOD
            ) ?: ""
            matchesImeId(currentDefault, context.packageName, ALKeyboardService::class.java.name)
        } catch (_: Throwable) {
            false
        }
    }

    internal fun isImeIdInEnabledList(
        enabledSetting: String,
        packageName: String,
        serviceClassName: String
    ): Boolean {
        if (enabledSetting.isBlank()) return false
        return enabledSetting.split(':')
            .any { entry -> matchesImeId(entry.substringBefore(';'), packageName, serviceClassName) }
    }

    internal fun matchesImeId(
        rawId: String,
        packageName: String,
        serviceClassName: String
    ): Boolean {
        if (rawId.isBlank()) return false
        val parsed = ComponentName.unflattenFromString(rawId)
        if (parsed != null) {
            return parsed.packageName == packageName && parsed.className == serviceClassName
        }
        return rawId.contains(serviceClassName)
    }

    fun openSystemInputMethodSettings(context: Context) {
        try {
            val intent = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Throwable) {}
    }

    fun showInputMethodPicker(context: Context) {
        try {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showInputMethodPicker()
        } catch (_: Throwable) {}
    }
}
