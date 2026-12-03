package com.example.util

expect class PlatformLock() {
    inline fun <T> sync(block: () -> T): T
}
