package com.example.ime.engine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection

fun SmartClipboardManager.startDesktopMonitoring(scope: CoroutineScope) {
    if (platformBinding == null) {
        var lastSeen = ""
        val pollJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                runCatching {
                    val clipboard = Toolkit.getDefaultToolkit().systemClipboard
                    if (clipboard.isDataFlavorAvailable(DataFlavor.stringFlavor)) {
                        val current = clipboard.getData(DataFlavor.stringFlavor) as? String
                        if (!current.isNullOrBlank() && current != lastSeen) {
                            lastSeen = current
                            addClip(current)
                        }
                    }
                }
                delay(1_200L)
            }
        }
        platformBinding = pollJob
        platformCleanup = { pollJob.cancel() }
    }
    startSweepLoop(scope)
}

fun SmartClipboardManager.copyToDesktopClipboard(text: String) {
    runCatching {
        val clipboard = Toolkit.getDefaultToolkit().systemClipboard
        clipboard.setContents(StringSelection(text), null)
    }
}
