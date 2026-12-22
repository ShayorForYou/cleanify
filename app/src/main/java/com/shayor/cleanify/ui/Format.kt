package com.shayor.cleanify.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Always a number, a space and a unit. */
fun bytes(value: Long): String = when {
    value >= 100L shl 30 -> "${value shr 30} GB"
    value >= 1000L shl 20 -> "%.1f GB".format(Locale.ENGLISH, value / (1 shl 30).toDouble())
    value >= 10L shl 20 -> "${value shr 20} MB"
    value >= 1000L shl 10 -> "%.1f MB".format(Locale.ENGLISH, value / (1 shl 20).toDouble())
    value > 0 -> "${maxOf(1, value shr 10)} KB"
    else -> "0 KB"
}

fun number(value: Int): String = "%,d".format(Locale.ENGLISH, value)

fun count(value: Int, one: String, many: String = one + "s") = "${number(value)} ${if (value == 1) one else many}"

private val dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

fun ago(millis: Long): String {
    val day = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    return when (val days = ChronoUnit.DAYS.between(day, LocalDate.now())) {
        0L -> "Today"
        1L -> "Yesterday"
        in 2..6 -> "$days days ago"
        else -> dateFormat.format(day)
    }
}
