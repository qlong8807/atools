package com.atools.app.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TimeFormatter {
    private val fullFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    private val dateFormat = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())

    fun full(timeMillis: Long): String = fullFormat.format(Date(timeMillis))
    fun short(timeMillis: Long): String = dateFormat.format(Date(timeMillis))
}
