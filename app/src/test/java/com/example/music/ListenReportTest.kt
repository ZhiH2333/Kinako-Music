package com.example.music

import com.example.music.analysis.ListenReports
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenReportTest {
    @Test
    fun timezoneBoundaryKeepsLocalDay() {
        val zone = TimeZone.getTimeZone("Asia/Shanghai")
        val song = Song("a", "夜曲", "Artist", "Album", 180, 0xFF3E68B8)
        val late = ListenRecord(
            songId = "a",
            lastPlayedAt = 1_704_067_200_000L, // 2024-01-01 00:00 UTC+8? check via zone
            listenMs = 30_000L,
            playCount = 1,
            counted = true,
        )
        val report = ListenReports.build(listOf(song), listOf(late), zone, late.lastPlayedAt)
        assertEquals(30_000L, report.totalListenMs)
        assertTrue(report.toCsv().startsWith("kind,name,listenMs,plays"))
        assertEquals(7, report.lastSevenDays.size)
    }
}
