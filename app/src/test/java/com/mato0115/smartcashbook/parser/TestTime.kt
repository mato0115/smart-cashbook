package com.mato0115.smartcashbook.parser

import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.TimeZone

object TestTime {
    val ZONE: ZoneId = ZoneId.of("Asia/Seoul")

    fun useSeoul() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"))
    }

    fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        return ZonedDateTime.of(year, month, day, hour, minute, 0, 0, ZONE).toInstant().toEpochMilli()
    }
}
