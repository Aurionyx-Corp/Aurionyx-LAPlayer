package com.example.util

actual class PlatformLock actual constructor() {
    actual inline fun <T> sync(block: () -> T): T = synchronized(this) { block() }
}
