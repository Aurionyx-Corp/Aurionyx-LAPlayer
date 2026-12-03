package com.example.util

import java.util.Calendar

actual fun currentTimeMillis(): Long = System.currentTimeMillis()

actual fun currentDayOfYear(): Int = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
