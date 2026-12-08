package com.wardrobe.shared

import com.wardrobe.shared.catalog.*
import org.junit.Assert.*
import org.junit.Test

/** 验证实际日历和窄屏日期条共享同一套公历规则。 */
class WearCalendarDateTest {
    /** 排除非标准和不存在的日期，并核对公历闰年。 */
    @Test
    fun validatesLeapYearsAndInput() {
        assertTrue(validWearDay("2000-02-29"))
        for (date in listOf("1900-02-29", "2026-02-29", "2026-2-10", "0000-01-01", "2026-04-31")) {
            assertFalse(date, validWearDay(date))
        }
    }

    /** 月网格从周一开始，日期步进可跨月和跨年。 */
    @Test
    fun buildsMondayGridAndStepsAcrossBoundaries() {
        assertEquals(listOf("", "2026-12-01"), wearMonthRows("2026-12-08").first().take(2))
        assertEquals("2024-02-29", stepWearDay("2024-03-01", -1))
        assertEquals("2027-01-01", stepWearDay("2026-12-31", 1))
    }
}
