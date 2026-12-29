package com.digma.watchapp.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.TimeZone

class HealthHistoryAggregationTest {

    @Test
    fun `buildHourlyPoints prefers 0x10 bucket sums over cumulative deltas without double counting`() {
        val record = HealthHistoryStore.DailyRecord(
            dateKey = "2026-11-12",
            lastReportedSteps = 850,
            caloriesKcal = 40,
            distanceMeters = 600,
            deltaHourlySteps = mutableMapOf(
                9 to 300,
                14 to 550
            ),
            bucketMinuteSteps = mutableMapOf(
                14 * 60 + 0 to 120,
                14 * 60 + 1 to 180
            )
        )

        val hourly = HealthHistoryStore.buildHourlyPoints(record)
        assertEquals(24, hourly.size)
        assertEquals(300, hourly[9].steps)
        assertEquals(300, hourly[14].steps)
        assertEquals(0, hourly[12].steps)
    }

    @Test
    fun `buildDailyPoints keeps last 7 sorted days and formats dd MM label`() {
        val records = (1..9).map { day ->
            HealthHistoryStore.DailyRecord(
                dateKey = "2026-11-0$day",
                lastReportedSteps = day * 1000,
                caloriesKcal = day * 40,
                distanceMeters = day * 700
            )
        }

        val daily = HealthHistoryStore.buildDailyPoints(records)
        assertEquals(7, daily.size)
        assertEquals("03.11", daily.first().label)
        assertEquals(3000, daily.first().steps)
        assertEquals("09.11", daily.last().label)
        assertEquals(9000, daily.last().steps)
    }

    @Test
    fun `resolveWatchEpochMs converts local wall-clock epoch back to UTC millis`() {
        val tz = TimeZone.getTimeZone("GMT+03:00")
        val utcSeconds = 1_794_480_000L
        val watchLocalSeconds = utcSeconds + 3 * 3600L
        val resolved = HealthHistoryStore.resolveWatchEpochMs(
            watchEpochSeconds = watchLocalSeconds,
            nowMs = (utcSeconds + 60L) * 1000L,
            timeZone = tz
        )
        assertEquals(utcSeconds * 1000L, resolved)
    }

    @Test
    fun `buildAllDailyPoints keeps full sorted history`() {
        val records = (1..15).map { day ->
            val dayStr = if (day < 10) "0$day" else "$day"
            HealthHistoryStore.DailyRecord(
                dateKey = "2026-11-$dayStr",
                lastReportedSteps = day * 1000,
                caloriesKcal = day * 40,
                distanceMeters = day * 700
            )
        }

        val allDaily = HealthHistoryStore.buildAllDailyPoints(records)
        assertEquals(15, allDaily.size)
        assertEquals("01.11", allDaily.first().label)
        assertEquals("15.11", allDaily.last().label)
    }

    @Test
    fun `calculateSummary computes correct metrics for week and month`() {
        // Create 10 days of data ending at 2026-11-14
        val points = (1..10).map { dayIdx ->
            val day = 4 + dayIdx // 5 to 14
            val dayStr = if (day < 10) "0$day" else "$day"
            com.digma.watchapp.model.DailyActivityPoint(
                dateKey = "2026-11-$dayStr",
                label = "$dayStr.11",
                steps = dayIdx * 1000, // 1000, 2000, ..., 10000
                caloriesKcal = dayIdx * 50,
                distanceMeters = dayIdx * 800
            )
        }

        // Fixed "today" = 2026-11-14 12:00:00 UTC
        val calendarNow = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.NOVEMBER, 14, 12, 0, 0)
        }
        val nowMs = calendarNow.timeInMillis

        // 7 days summary (from 2026-11-08 to 2026-11-14, which corresponds to dayIdx 4..10)
        // Steps for dayIdx 4..10: 4000, 5000, 6000, 7000, 8000, 9000, 10000 -> Sum = 49000
        val weekSummary = HealthHistoryStore.calculateSummary(
            points = points,
            periodDays = 7,
            stepGoal = 8000,
            nowMs = nowMs
        )

        assertEquals(com.digma.watchapp.model.SummaryPeriod.WEEK, weekSummary.period)
        assertEquals(49000, weekSummary.totalSteps)
        assertEquals(7000, weekSummary.averageStepsPerDay)
        assertEquals(7, weekSummary.activeDaysCount)
        assertEquals(7, weekSummary.totalDaysCount)
        assertEquals(3, weekSummary.goalReachedDaysCount) // 8000, 9000, 10000
        assertEquals(10000, weekSummary.bestDaySteps)
        assertEquals("14.11", weekSummary.bestDayDate)

        // 30 days summary (all 10 days fall within 30 days window)
        // Total steps = sum(1..10)*1000 = 55000
        val monthSummary = HealthHistoryStore.calculateSummary(
            points = points,
            periodDays = 30,
            stepGoal = 8000,
            nowMs = nowMs
        )

        assertEquals(com.digma.watchapp.model.SummaryPeriod.MONTH, monthSummary.period)
        assertEquals(55000, monthSummary.totalSteps)
        assertEquals(5500, monthSummary.averageStepsPerDay)
        assertEquals(10, monthSummary.activeDaysCount)
        assertEquals(30, monthSummary.totalDaysCount)
        assertEquals(3, monthSummary.goalReachedDaysCount)
    }

    @Test
    fun `calculateSummary ignores future date keys beyond nowMs`() {
        val calendarNow = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.NOVEMBER, 14, 12, 0, 0)
        }
        val points = listOf(
            com.digma.watchapp.model.DailyActivityPoint("2026-11-14", "14.11", 4000, 150, 3000),
            com.digma.watchapp.model.DailyActivityPoint("2026-11-20", "20.11", 9000, 400, 7000)
        )
        val summary = HealthHistoryStore.calculateSummary(
            points = points,
            periodDays = 7,
            stepGoal = 8000,
            nowMs = calendarNow.timeInMillis
        )
        assertEquals(4000, summary.totalSteps)
        assertEquals(1, summary.activeDaysCount)
    }

    @Test
    fun `midday watch counter reset preserves accumulated daily and hourly steps`() {
        val existing = HealthHistoryStore.DailyRecord(
            dateKey = "2026-11-14",
            lastReportedSteps = 3000,
            lastWatchSteps = 3000,
            deltaHourlySteps = mutableMapOf(10 to 3000)
        )
        HealthHistoryStore.applyCurrentActivityToRecord(existing, steps = 100, caloriesKcal = 120, distanceMeters = 2000, hour = 14)
        HealthHistoryStore.applyCurrentActivityToRecord(existing, steps = 250, caloriesKcal = 130, distanceMeters = 2150, hour = 14)

        assertEquals(3250, existing.lastReportedSteps)
        assertEquals(250, existing.lastWatchSteps)
        assertEquals(250, existing.deltaHourlySteps[14])
        assertEquals(3000, existing.deltaHourlySteps[10])
    }

    @Test
    fun `isValidSpO2 and isValidBloodPressure enforce sensor bounds`() {
        org.junit.Assert.assertFalse(HealthHistoryStore.isValidSpO2(79))
        org.junit.Assert.assertTrue(HealthHistoryStore.isValidSpO2(80))
        org.junit.Assert.assertTrue(HealthHistoryStore.isValidSpO2(98))
        org.junit.Assert.assertTrue(HealthHistoryStore.isValidSpO2(100))
        org.junit.Assert.assertFalse(HealthHistoryStore.isValidSpO2(101))

        org.junit.Assert.assertTrue(HealthHistoryStore.isValidBloodPressure(120, 80))
        org.junit.Assert.assertFalse(HealthHistoryStore.isValidBloodPressure(80, 80))
        org.junit.Assert.assertFalse(HealthHistoryStore.isValidBloodPressure(70, 90))
        org.junit.Assert.assertFalse(HealthHistoryStore.isValidBloodPressure(59, 40))
        org.junit.Assert.assertFalse(HealthHistoryStore.isValidBloodPressure(251, 90))
        org.junit.Assert.assertFalse(HealthHistoryStore.isValidBloodPressure(120, 29))
        org.junit.Assert.assertFalse(HealthHistoryStore.isValidBloodPressure(200, 181))
    }
}
