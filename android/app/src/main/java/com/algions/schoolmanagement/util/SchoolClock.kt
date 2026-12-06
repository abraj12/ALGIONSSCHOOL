package com.algions.schoolmanagement.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * School calendar/clock aligned with the backend `app.school.timezone` (`Asia/Kolkata`)
 * so attendance dates, timetable slots, and status indicators agree regardless of the
 * device's local timezone setting.
 */
object SchoolClock {
    val schoolZoneId: ZoneId = ZoneId.of("Asia/Kolkata")

    fun today(zoneId: ZoneId = schoolZoneId): LocalDate = LocalDate.now(zoneId)

    fun nowTime(zoneId: ZoneId = schoolZoneId): LocalTime = LocalTime.now(zoneId)

    fun todayDayOfWeek(zoneId: ZoneId = schoolZoneId): DayOfWeek = ZonedDateTime.now(zoneId).dayOfWeek
}
