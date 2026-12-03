package com.example.util

import java.time.LocalDate

actual fun currentTimeMillis(): Long = System.currentTimeMillis()

actual fun currentDayOfYear(): Int = LocalDate.now().dayOfYear
