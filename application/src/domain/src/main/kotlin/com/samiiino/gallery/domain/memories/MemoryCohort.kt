package com.samiiino.gallery.domain.memories

import com.samiiino.gallery.domain.media.LOCAL_CAPTURE_ZONE
import java.time.LocalDate
import java.time.ZoneId

enum class MemoryMilestoneUnit(internal val tag: Char) {
    MONTHS('M'), YEARS('Y'), HALF_YEARS('H'),

    /** The last seven days, one calendar month, one calendar year, and a day with unusually many photos. */
    RECENT('W'), MONTH_RECAP('C'), YEAR_RECAP('A'), BIG_DAY('B'),
}

data class MemoryMilestone(val unit: MemoryMilestoneUnit, val amount: Int) {
    init {
        require(
            when (unit) {
                MemoryMilestoneUnit.MONTHS -> amount in MONTH_MILESTONES
                else -> amount >= 1
            },
        )
    }
}

data class MemoryInstantRange(val startMillis: Long, val endMillisExclusive: Long)

data class MemoryCohort(val milestone: MemoryMilestone, val targetEpochDay: Long, val timeZoneId: String) {
    init {
        ZoneId.of(timeZoneId)
    }

    val id: String
        get() = "${milestone.unit.tag}${milestone.amount}:$targetEpochDay"

    val targetDate: LocalDate get() = LocalDate.ofEpochDay(targetEpochDay)

    /** How many days, starting at the target, belong to this memory. */
    val days: Long
        get() = when (milestone.unit) {
            MemoryMilestoneUnit.RECENT -> RECENT_DAYS
            MemoryMilestoneUnit.MONTH_RECAP -> targetDate.lengthOfMonth().toLong()
            MemoryMilestoneUnit.YEAR_RECAP -> targetDate.lengthOfYear().toLong()
            else -> 1L
        }

    fun instantRange(): MemoryInstantRange = MemoryInstantRange(
        startMillis = targetDate.atStartOfDay(LOCAL_CAPTURE_ZONE).toInstant().toEpochMilli(),
        endMillisExclusive = targetDate.plusDays(days).atStartOfDay(LOCAL_CAPTURE_ZONE).toInstant().toEpochMilli(),
    )

    companion object {
        fun parse(id: String, timeZoneId: String): MemoryCohort? {
            val match = ID.matchEntire(id) ?: return null
            val unit = MemoryMilestoneUnit.entries.first { it.tag == match.groupValues[1].single() }
            val amount = match.groupValues[2].toIntOrNull() ?: return null
            val day = match.groupValues[3].toLongOrNull() ?: return null
            return try {
                MemoryCohort(MemoryMilestone(unit, amount), day, timeZoneId).also { it.instantRange() }
            } catch (_: IllegalArgumentException) {
                null
            } catch (_: ArithmeticException) {
                null
            } catch (_: java.time.DateTimeException) {
                null
            }
        }

        private val ID = Regex("([MYHWCAB])([1-9][0-9]*):(0|-?[1-9][0-9]*)")
    }
}

fun memoryCohorts(today: LocalDate, earliestYear: Int, timeZoneId: String): List<MemoryCohort> = buildList {
    for (months in MONTH_MILESTONES) {
        add(MemoryCohort(MemoryMilestone(MemoryMilestoneUnit.MONTHS, months), today.minusMonths(months.toLong()).toEpochDay(), timeZoneId))
    }
    for (years in 1..today.year - earliestYear) {
        add(MemoryCohort(MemoryMilestone(MemoryMilestoneUnit.YEARS, years), today.minusYears(years.toLong()).toEpochDay(), timeZoneId))
        val half = today.minusMonths(12L * years + 6)
        if (half.year >= earliestYear) add(MemoryCohort(MemoryMilestone(MemoryMilestoneUnit.HALF_YEARS, years), half.toEpochDay(), timeZoneId))
    }
}

/**
 * Memories that do not depend on anything having happened on this date: the last week, recent months, whole years and the
 * busiest days. [dayCounts] maps an epoch day to the number of items taken on it.
 */
fun memoryRecaps(today: LocalDate, dayCounts: Map<Long, Int>, timeZoneId: String): List<MemoryCohort> = buildList {
    if (dayCounts.isEmpty()) return@buildList
    fun cohort(unit: MemoryMilestoneUnit, amount: Int, start: LocalDate) =
        MemoryCohort(MemoryMilestone(unit, amount), start.toEpochDay(), timeZoneId)
    fun has(cohort: MemoryCohort) = (cohort.targetEpochDay until cohort.targetEpochDay + cohort.days).any { it in dayCounts }

    cohort(MemoryMilestoneUnit.RECENT, 1, today.minusDays(RECENT_DAYS - 1)).takeIf(::has)?.let(::add)
    for (back in 0 until RECAP_MONTHS) {
        cohort(MemoryMilestoneUnit.MONTH_RECAP, back + 1, today.minusMonths(back.toLong()).withDayOfMonth(1))
            .takeIf(::has)?.let(::add)
    }
    val earliest = LocalDate.ofEpochDay(dayCounts.keys.min()).year
    for (year in today.year downTo earliest) {
        cohort(MemoryMilestoneUnit.YEAR_RECAP, today.year - year + 1, LocalDate.of(year, 1, 1)).takeIf(::has)?.let(::add)
    }
    dayCounts.entries.filter { it.value >= BIG_DAY_ITEMS && it.key <= today.toEpochDay() }
        .sortedByDescending { it.value }.take(BIG_DAYS).sortedByDescending { it.key }
        .forEach { add(cohort(MemoryMilestoneUnit.BIG_DAY, 1, LocalDate.ofEpochDay(it.key))) }
}

fun memoryDayCandidates(targetEpochDay: Long): List<Long> =
    listOf(targetEpochDay) + (1..MEMORY_DAY_REACH).flatMap { listOf(targetEpochDay - it, targetEpochDay + it) }

fun MemoryCohort.onDay(epochDay: Long): MemoryCohort = copy(targetEpochDay = epochDay)

const val MEMORY_DAY_REACH = 3

private const val RECENT_DAYS = 7L
private const val RECAP_MONTHS = 12
private const val BIG_DAY_ITEMS = 10
private const val BIG_DAYS = 8

private val MONTH_MILESTONES = 1..11
