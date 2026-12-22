package com.shayor.cleanify.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

enum class Span(val label: String, val days: Int) { Days("Days", 1), Weeks("Weeks", 7), Months("Months", 30) }

/** Bytes that arrived and bytes that were freed inside one step. [slots] splits the arrivals into equal slices of time. */
data class Bucket(val top: String, val bottom: String, val added: Long, val freed: Long, val slots: List<Long>) {
    val total get() = added + freed
}

/** Adds up bytes over time, for all spans at once, so one pass over the files is enough. */
class Tally(private val end: Long) {
    private val cells = Array(Span.entries.size) { LongArray(BUCKETS * SLOTS) }

    fun add(time: Long, bytes: Long) {
        val age = end - time
        if (age <= 0 || age >= OLDEST) return
        for (span in cells.indices) {
            val slot = LENGTHS[span] / SLOTS
            val back = age / slot
            if (back < BUCKETS * SLOTS) cells[span][BUCKETS * SLOTS - 1 - back.toInt()] += bytes
        }
    }

    fun slots(span: Span, bucket: Int): List<Long> = List(SLOTS) { cells[span.ordinal][bucket * SLOTS + it] }

    companion object {
        const val BUCKETS = 7
        const val SLOTS = 7
        private const val DAY = 86_400_000L
        private val LENGTHS = LongArray(Span.entries.size) { Span.entries[it].days * DAY }
        private val OLDEST = LENGTHS.max() * BUCKETS

        /** The next local midnight, so the last bucket is today. */
        fun endOf(now: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
            Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    }
}

object Timeline {
    fun of(added: Tally, freed: Tally, span: Span, today: LocalDate = LocalDate.now()): List<Bucket> = List(Tally.BUCKETS) { i ->
        val first = today.plusDays(1).minusDays((Tally.BUCKETS - i).toLong() * span.days)
        val slots = added.slots(span, i)
        Bucket(
            top = "${first.dayOfMonth}",
            bottom = if (span == Span.Days) first.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH) else first.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
            added = slots.sum(), freed = freed.slots(span, i).sum(), slots = slots,
        )
    }
}
