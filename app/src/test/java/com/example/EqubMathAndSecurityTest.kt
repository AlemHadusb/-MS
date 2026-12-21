package com.example

import com.example.data.model.EqubCashier
import com.example.data.model.EqubMember
import com.example.data.model.MemberFilter
import com.example.data.model.PaymentLog
import com.example.data.repository.CsvJsonBackupHelper
import com.example.data.repository.XlsxExportHelper
import com.example.security.EthiopianDate
import com.example.security.FormatUtils
import com.example.security.SecurityUtils
import com.example.ui.viewmodel.EqubViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.Calendar
import java.util.zip.ZipInputStream

class EqubMathAndSecurityTest {

    @Test
    fun sampleMemberMathMatchesSpecification() {
        val sample = EqubMember.seedSampleMember()
        assertEquals(1, sample.serial)
        assertEquals("ኣለም ሓዱሽ", sample.name)
        assertEquals("001", sample.memberId)
        assertEquals("0985005583", sample.phone)
        assertEquals(10_000L, sample.dailyRate)
        assertEquals(40_000L, sample.collected)
        assertEquals(150_000L, sample.taken)
        assertEquals(20_000L, sample.serviceFee)
        assertEquals(-130_000L, sample.balance)
        assertEquals(4, sample.nextEmptyDay())
        assertEquals("-130,000 ብር", FormatUtils.formatBirr(sample.balance))
    }

    @Test
    fun summaryCalculationAggregatesAllMembers() {
        val today = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 19, 10, 30, 0)
        }.timeInMillis
        val yesterday = today - 24 * 60 * 60 * 1000L

        // m1: day 1 (20k) + day 2 (10k) paid today, day 3 (10k) paid yesterday -> 30k today
        val m1 = EqubMember.seedSampleMember().copy(
            dayTimestamps = mapOf(
                1 to today,
                2 to today - 60_000L,
                3 to yesterday
            )
        )
        val m2 = EqubMember(
            serial = 2,
            name = "ሰላም",
            memberId = "RQ-02",
            phone = "0911223344",
            dailyRate = 5_000L,
            days = mapOf(1 to 50_000L),
            dayTimestamps = mapOf(1 to today),
            taken = 0L,
            serviceFee = 5_000L
        ) // bal +45k, 50k today
        val m3 = EqubMember(
            serial = 3,
            name = "ሃይለ",
            memberId = "RQ-03",
            phone = "0922334455",
            dailyRate = 5_000L,
            days = mapOf(1 to 10_000L),
            dayTimestamps = mapOf(1 to yesterday),
            taken = 8_000L,
            serviceFee = 2_000L
        ) // bal 0, 0 today

        val summary = EqubViewModel.computeSummary(listOf(m1, m2, m3), referenceMillis = today)
        assertEquals(3, summary.totalMembers)
        assertEquals(100_000L, summary.totalCollected)
        assertEquals(158_000L, summary.totalTaken)
        assertEquals(27_000L, summary.totalServiceFee)
        assertEquals(80_000L, summary.todayIncome)
        assertEquals(-85_000L, summary.netBalance)
        assertEquals(1, summary.negativeCount)
        assertEquals(1, summary.positiveCount)
        assertEquals(1, summary.zeroCount)
    }

    @Test
    fun ethiopianCalendarDateAndTimeFormattingAreAccurate() {
        val newYear2017 = FormatUtils.gregorianToEthiopian(2024, 9, 11)
        assertEquals(2017, newYear2017.year)
        assertEquals(1, newYear2017.month)
        assertEquals(1, newYear2017.day)
        assertEquals("መስከረም 1, 2017 ዓ.ም", newYear2017.formatted())

        val pagume6 = FormatUtils.gregorianToEthiopian(2023, 9, 11)
        assertEquals(2015, pagume6.year)
        assertEquals(13, pagume6.month)
        assertEquals(6, pagume6.day)
        assertEquals("ጳጉሜን 6, 2015 ዓ.ም", pagume6.formatted())

        val tahsas10 = FormatUtils.gregorianToEthiopian(2026, 12, 19)
        assertEquals(2019, tahsas10.year)
        assertEquals(4, tahsas10.month)
        assertEquals(10, tahsas10.day)
        assertEquals("ታሕሳስ 10, 2019 ዓ.ም", tahsas10.formatted())

        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 19, 6, 5, 0)
        }
        assertEquals("12:05 ንግሆ", FormatUtils.formatEthiopianTime(cal.timeInMillis))

        cal.set(Calendar.HOUR_OF_DAY, 14)
        cal.set(Calendar.MINUTE, 30)
        assertEquals("8:30 ቀትሪ", FormatUtils.formatEthiopianTime(cal.timeInMillis))

        cal.set(Calendar.HOUR_OF_DAY, 20)
        cal.set(Calendar.MINUTE, 15)
        assertEquals("2:15 ምሸት", FormatUtils.formatEthiopianTime(cal.timeInMillis))

        cal.set(Calendar.HOUR_OF_DAY, 2)
        cal.set(Calendar.MINUTE, 45)
        assertEquals("8:45 ለይቲ", FormatUtils.formatEthiopianTime(cal.timeInMillis))
    }

    @Test
    fun pinHashingAndDeviceBindingVerification() {
        val defaultHash = SecurityUtils.defaultAdminPinHash()
        assertEquals(defaultHash, SecurityUtils.hashPin("4400"))
        assertFalse(defaultHash == SecurityUtils.hashPin("1234"))

        val deviceId = SecurityUtils.generateDeviceId()
        val sig = SecurityUtils.computeDeviceSignature(deviceId)
        assertTrue(SecurityUtils.verifyDeviceBinding(deviceId, sig))
        assertFalse(SecurityUtils.verifyDeviceBinding(deviceId, "tampered-signature"))
    }

    @Test
    fun csvAndJsonBackupRoundTrip() {
        val sample = EqubMember.seedSampleMember()
        val csv = CsvJsonBackupHelper.exportCsv(listOf(sample))
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("ኣለም ሓዱሽ"))
        assertTrue(csv.contains("-130000"))

        val json = CsvJsonBackupHelper.exportJson(listOf(sample), "device-abc")
        val parsed = CsvJsonBackupHelper.parseJsonBackup(json)
        assertNotNull(parsed)
        assertEquals("device-abc", parsed!!.deviceId)
        assertEquals(1, parsed.members.size)
        val restored = parsed.members.first().toEntity()
        assertEquals(sample.collected, restored.collected)
        assertEquals(sample.balance, restored.balance)
    }

    @Test
    fun miniAppGeneratorEmbedsUrlAndTigrinyaStrings() {
        val url = "https://script.google.com/macros/s/abc123/exec"
        val html = com.example.data.repository.MemberMiniAppGenerator.generateHtml(url, "")
        assertTrue(html.contains(url))
        assertTrue(html.contains("ዕቁብ ምሕደራ"))
        assertTrue(html.contains("መፍለይ ቁፅሪ"))
        assertTrue(html.contains("Balance ብር"))
        assertTrue(html.contains("ኣለም ሓዱሽ"))
        assertTrue(html.contains("0985 00 5583"))
        assertTrue(html.contains("0707 66 5583"))
        assertTrue(html.contains("t.me/AlemHadush"))
        assertTrue(html.contains("መስከረም"))
        assertTrue(html.contains("ታሕሳስ"))
        assertFalse(html.contains("ጽ"))
    }

    @Test
    fun ethiopianCalendarJdnAndCycleMappingAreAccurate() {
        // 2026-12-20 = Tahsas 11, 2019, Sunday (index 6 = እ)
        val jdn = FormatUtils.gregorianToJdn(2026, 12, 20)
        val eth = FormatUtils.jdnToEthiopian(jdn)
        assertEquals(2019, eth.year)
        assertEquals(4, eth.month)
        assertEquals(11, eth.day)
        assertEquals(6, FormatUtils.dayOfWeekIndexFromJdn(jdn))
        assertEquals(jdn, FormatUtils.ethiopianToJdn(2019, 4, 11))

        // Pagume days in leap (2015 % 4 == 3 -> 6) vs non-leap (2019 % 4 == 3 -> 6, 2018 % 4 == 2 -> 5)
        assertEquals(30, FormatUtils.ethiopianDaysInMonth(2019, 4))
        assertEquals(6, FormatUtils.ethiopianDaysInMonth(2015, 13))
        assertEquals(5, FormatUtils.ethiopianDaysInMonth(2018, 13))

        // Cycle day 1..365 mapping
        val dec1Start = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 10, 8, 0, 0)
        }.timeInMillis
        val member = EqubMember.seedSampleMember().copy(cycleStartMillis = dec1Start)
        val day1Jdn = member.jdnForEqubDay(1)
        val day11Jdn = member.jdnForEqubDay(11)
        assertEquals(10, day11Jdn - day1Jdn)
        assertEquals(1, member.equbDayForJdn(day1Jdn))
        assertEquals(365, member.equbDayForJdn(day1Jdn + 364))
        assertEquals(null, member.equbDayForJdn(day1Jdn + 365))
    }

    @Test
    fun tigrinyaWeekdayLabelsMatchCalendarColumns() {
        assertEquals(
            listOf("ሰኑ", "ሰሉ", "ሮብ", "ሓሙ", "ዓር", "ቀዳ", "ሰን"),
            EthiopianDate.WEEKDAY_SHORT_LABELS
        )
    }

    @Test
    fun xlsxExportGeneratesValidWorkbookForAllBalanceFilters() {
        val neg = EqubMember.seedSampleMember() // 001, bal -130,000
        val pos = EqubMember(
            id = 2,
            serial = 2,
            name = "ሰላም",
            memberId = "002",
            phone = "0911223344",
            dailyRate = 5_000L,
            days = mapOf(1 to 50_000L),
            taken = 0L,
            serviceFee = 5_000L
        ) // bal +45,000
        val zero = EqubMember(
            id = 3,
            serial = 3,
            name = "ሃይለ",
            memberId = "003",
            phone = "0922334455",
            dailyRate = 5_000L,
            days = mapOf(1 to 10_000L),
            taken = 8_000L,
            serviceFee = 2_000L
        ) // bal 0
        val all = listOf(neg, pos, zero)

        fun readZipEntries(bytes: ByteArray): Map<String, String> {
            val map = linkedMapOf<String, String>()
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    map[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                    entry = zis.nextEntry
                }
            }
            return map
        }

        val allEntries = readZipEntries(XlsxExportHelper.exportMembersToXlsx(all, MemberFilter.ALL))
        assertTrue(allEntries.containsKey("[Content_Types].xml"))
        assertTrue(allEntries.containsKey("xl/workbook.xml"))
        assertTrue(allEntries.containsKey("xl/styles.xml"))
        val allSheet = allEntries["xl/worksheets/sheet1.xml"]!!
        assertTrue(allSheet.contains("ዕቁብ ምሕደራ"))
        assertTrue(allSheet.contains("1 ዓመት / 365 መዓልቲ"))
        assertTrue(allSheet.contains("መዓልቲ 365"))
        assertFalse(allSheet.contains("መዓልቲ 366"))
        assertTrue(allSheet.contains("ኣለም ሓዱሽ"))
        assertTrue(allSheet.contains("ሰላም"))
        assertTrue(allSheet.contains("ሃይለ"))

        val negSheet = readZipEntries(XlsxExportHelper.exportMembersToXlsx(all, MemberFilter.NEGATIVE))["xl/worksheets/sheet1.xml"]!!
        assertTrue(negSheet.contains("ኣለም ሓዱሽ"))
        assertFalse(negSheet.contains("ሰላም"))
        assertFalse(negSheet.contains("ሃይለ"))

        val posSheet = readZipEntries(XlsxExportHelper.exportMembersToXlsx(all, MemberFilter.POSITIVE))["xl/worksheets/sheet1.xml"]!!
        assertTrue(posSheet.contains("ሰላም"))
        assertFalse(posSheet.contains("ኣለም ሓዱሽ"))

        val zeroSheet = readZipEntries(XlsxExportHelper.exportMembersToXlsx(all, MemberFilter.ZERO))["xl/worksheets/sheet1.xml"]!!
        assertTrue(zeroSheet.contains("ሃይለ"))
        assertFalse(zeroSheet.contains("ሰላም"))
    }

    @Test
    fun cashierDailyCollectionSummariesFilterC001AndC002Today() {
        val today = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 20, 11, 0, 0)
        }.timeInMillis
        val yesterday = today - 24 * 60 * 60 * 1000L

        val cashiers = listOf(
            EqubCashier(id = 1, name = "ሳራ", username = "C001", phone = "0911111111", pinHash = "h1"),
            EqubCashier(id = 2, name = "ዳዊት", username = "C002", phone = "0922222222", pinHash = "h2")
        )
        val logs = listOf(
            PaymentLog(1, 1, "001", "ኣለም", 1, 10_000L, "ሳራ", "C001", "CASHIER", today),
            PaymentLog(2, 2, "002", "ሰላም", 1, 15_000L, "ሳራ", "C001", "CASHIER", today - 30_000L),
            PaymentLog(3, 1, "001", "ኣለም", 2, 20_000L, "ሳራ", "C001", "CASHIER", yesterday),
            PaymentLog(4, 3, "003", "ሃይለ", 1, 30_000L, "ዳዊት", "C002", "CASHIER", today),
            PaymentLog(5, 4, "004", "ሚኪኤል", 1, 5_000L, "ኣመሓዳሪ", "ADMIN", "ADMIN", today)
        )

        val summaries = EqubViewModel.computeTodayCollectorSummaries(cashiers, logs, referenceMillis = today)
        val c001 = summaries.first { it.username == "C001" }
        val c002 = summaries.first { it.username == "C002" }
        val admin = summaries.first { it.username == "ADMIN" }

        assertEquals(25_000L, c001.todayAmount)
        assertEquals(2, c001.todayPaymentCount)
        assertEquals(30_000L, c002.todayAmount)
        assertEquals(1, c002.todayPaymentCount)
        assertEquals(5_000L, admin.todayAmount)
        assertEquals(1, admin.todayPaymentCount)

        assertTrue(EqubViewModel.matchesCollectorFilter(logs[0], "c001"))
        assertFalse(EqubViewModel.matchesCollectorFilter(logs[0], "C002"))
        assertTrue(EqubViewModel.matchesCollectorFilter(logs[4], "ADMIN"))
    }

    @Test
    fun hasPaidTodayDetectsPaidVsUnpaidMembersToday() {
        val today = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 20, 14, 0, 0)
        }.timeInMillis
        val yesterday = today - 24 * 60 * 60 * 1000L

        val paidTodayMember = EqubMember(
            id = 1,
            serial = 1,
            name = "ኣለም",
            memberId = "001",
            phone = "0985005583",
            dailyRate = 10_000L,
            days = mapOf(1 to 10_000L, 2 to 10_000L),
            dayTimestamps = mapOf(1 to yesterday, 2 to today)
        )
        val unpaidTodayMember = EqubMember(
            id = 2,
            serial = 2,
            name = "ሰላም",
            memberId = "002",
            phone = "0911223344",
            dailyRate = 10_000L,
            days = mapOf(1 to 10_000L),
            dayTimestamps = mapOf(1 to yesterday)
        )

        assertTrue(paidTodayMember.hasPaidToday(today))
        assertFalse(unpaidTodayMember.hasPaidToday(today))
    }
}
