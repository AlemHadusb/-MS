package com.example

import com.example.data.model.EqubCashier
import com.example.data.model.EqubMember
import com.example.data.model.MemberFilter
import com.example.data.model.PaymentLog
import com.example.data.repository.CsvJsonBackupHelper
import com.example.data.repository.XlsxExportHelper
import com.example.data.repository.XlsxImportHelper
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
        assertEquals(10_000L, sample.effectiveServiceFee)
        assertEquals(-110_000L, sample.balance)
        assertEquals(4, sample.nextEmptyDay())
        assertEquals("-110,000 ብር", FormatUtils.formatBirr(sample.balance))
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
        ) // bal +2k, auto fee 5k, 0 today

        val summary = EqubViewModel.computeSummary(listOf(m1, m2, m3), referenceMillis = today)
        assertEquals(3, summary.totalMembers)
        assertEquals(100_000L, summary.totalCollected)
        // m1: effectiveTaken = 150k - 10k = 140k, m2: max(0, 0 - 5k) = 0, m3: 8k - 5k = 3k -> 143k
        assertEquals(143_000L, summary.totalTaken)
        assertEquals(20_000L, summary.totalServiceFee)
        assertEquals(80_000L, summary.todayIncome)
        assertEquals(-58_000L, summary.netBalance)
        assertEquals(1, summary.negativeCount)
        assertEquals(2, summary.positiveCount)
        assertEquals(0, summary.zeroCount)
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
    fun normalizePhoneHandlesInternationalPunctuationAndMissingLeadingZero() {
        assertEquals("0985005583", SecurityUtils.normalizePhone("0985005583"))
        assertEquals("0985005583", SecurityUtils.normalizePhone("+251 985-005-583"))
        assertEquals("0985005583", SecurityUtils.normalizePhone("251985005583"))
        assertEquals("0985005583", SecurityUtils.normalizePhone("(098) 500.5583"))
        assertEquals("0985005583", SecurityUtils.normalizePhone("985005583"))
        assertEquals("0707665583", SecurityUtils.normalizePhone("707665583"))
        assertEquals("07123456", SecurityUtils.normalizePhone("+291 712-3456"))
        assertEquals("07123456", SecurityUtils.normalizePhone("2917123456"))
    }

    @Test
    fun csvAndJsonBackupRoundTrip() {
        val sample = EqubMember.seedSampleMember()
        val csv = CsvJsonBackupHelper.exportCsv(listOf(sample))
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("ኣለም ሓዱሽ"))
        assertTrue(csv.contains("-110000"))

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
        assertTrue(html.contains("እምነት ዕቁብ"))
        assertTrue(html.contains("መፍለይ ቁፅሪ"))
        assertTrue(html.contains("Balance ብር"))
        assertTrue(html.contains("ኣለም ሓዱሽ"))
        assertTrue(html.contains("0985 00 5583"))
        assertTrue(html.contains("0707 66 5583"))
        assertTrue(html.contains("t.me/AlemHadush"))
        assertTrue(html.contains("መስከረም"))
        assertTrue(html.contains("ታሕሳስ"))
        assertTrue(html.contains("ዓውደ ኣዋርሕ"))
        assertTrue(html.contains("ሰንጠረዥ 1–365"))
        assertTrue(html.contains("ሰኑ"))
        assertTrue(html.contains("ሰን"))
        assertTrue(html.contains("ዝተኸፈለ"))
        assertTrue(html.contains("ዝተመረፀ"))
        assertFalse(html.contains("ጽ"))
    }

    @Test
    fun xlsxExportAndImportRoundTripPreservesAllFieldsAnd365Days() {
        val m1 = EqubMember(
            serial = 1,
            name = "ኣለም ሓዱሽ",
            memberId = "001",
            phone = "0985005583",
            dailyRate = 10_000L,
            days = mapOf(1 to 20_000L, 15 to 10_000L, 365 to 10_000L),
            taken = 150_000L,
            serviceFee = 20_000L
        )
        val m2 = EqubMember(
            serial = 2,
            name = "ሰላም",
            memberId = "002",
            phone = "0911223344",
            dailyRate = 5_000L,
            days = mapOf(1 to 5_000L, 2 to 5_000L),
            taken = 0L,
            serviceFee = 1_000L
        )

        val bytes = XlsxExportHelper.exportMembersToXlsx(listOf(m1, m2), MemberFilter.ALL)
        val restored = XlsxImportHelper.parseMembersFromXlsx(bytes)

        assertEquals(2, restored.size)
        val r1 = restored[0]
        assertEquals(1, r1.serial)
        assertEquals("001", r1.memberId)
        assertEquals("ኣለም ሓዱሽ", r1.name)
        assertEquals("0985005583", r1.phone)
        assertEquals(10_000L, r1.dailyRate)
        assertEquals(150_000L, r1.taken)
        assertEquals(10_000L, r1.serviceFee)
        assertEquals(40_000L, r1.collected)
        assertEquals(10_000L, r1.days[365])

        val r2 = restored[1]
        assertEquals("002", r2.memberId)
        assertEquals("ሰላም", r2.name)
        assertEquals(10_000L, r2.collected)
        assertEquals(5_000L, r2.serviceFee)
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
            taken = 10_000L,
            serviceFee = 5_000L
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
        assertTrue(allSheet.contains("እምነት ዕቁብ"))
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

    @Test
    fun profileSummaryUses30DayServiceFeeCycleAndSignedBalanceDays() {
        fun memberWith(dailyRate: Long, collected: Long, taken: Long = 0L) = EqubMember(
            serial = 1,
            name = "ፈተነ",
            memberId = "001",
            phone = "0911000000",
            dailyRate = dailyRate,
            days = if (collected > 0L) mapOf(1 to collected) else emptyMap(),
            taken = taken,
            serviceFee = 999L // ignored by Customer Profile rule
        )

        // 0 paid
        val s0 = memberWith(1_000L, 0L).computeProfileSummary()
        assertEquals(0.0, s0.paidDays, 0.0001)
        assertEquals(0, s0.serviceFeeCycles)
        assertEquals(0L, s0.serviceFee)
        assertEquals(0L, s0.netSavings)
        assertEquals(0L, s0.balance)
        assertEquals(0.0, s0.balanceDays, 0.0001)

        // Day 1
        val s1 = memberWith(1_000L, 1_000L).computeProfileSummary()
        assertEquals(1.0, s1.paidDays, 0.0001)
        assertEquals(1, s1.serviceFeeCycles)
        assertEquals(1_000L, s1.serviceFee)
        assertEquals(0L, s1.netSavings)

        // Day 30
        val s30 = memberWith(1_000L, 30_000L).computeProfileSummary()
        assertEquals(30.0, s30.paidDays, 0.0001)
        assertEquals(1, s30.serviceFeeCycles)
        assertEquals(1_000L, s30.serviceFee)
        assertEquals(29_000L, s30.netSavings)

        // Day 31
        val s31 = memberWith(1_000L, 31_000L).computeProfileSummary()
        assertEquals(31.0, s31.paidDays, 0.0001)
        assertEquals(2, s31.serviceFeeCycles)
        assertEquals(2_000L, s31.serviceFee)
        assertEquals(29_000L, s31.netSavings)

        // Day 60
        val s60 = memberWith(1_000L, 60_000L).computeProfileSummary()
        assertEquals(2, s60.serviceFeeCycles)
        assertEquals(2_000L, s60.serviceFee)
        assertEquals(58_000L, s60.netSavings)

        // Day 61
        val s61 = memberWith(1_000L, 61_000L).computeProfileSummary()
        assertEquals(3, s61.serviceFeeCycles)
        assertEquals(3_000L, s61.serviceFee)
        assertEquals(58_000L, s61.netSavings)

        // Debt example: balance = -10,000, daily = 1,000 -> -10 days; paying +1,000 -> -9,000, -9 days
        val debt10 = memberWith(1_000L, 10_000L, taken = 19_000L).computeProfileSummary()
        assertEquals(1_000L, debt10.serviceFee)
        assertEquals(9_000L, debt10.netSavings)
        assertEquals(-10_000L, debt10.balance)
        assertEquals(-10.0, debt10.balanceDays, 0.0001)
        assertEquals("-10 መዓልቲ", FormatUtils.formatDays(debt10.balanceDays, showPlusSign = true))

        val debt9 = memberWith(1_000L, 11_000L, taken = 19_000L).computeProfileSummary()
        assertEquals(-9_000L, debt9.balance)
        assertEquals(-9.0, debt9.balanceDays, 0.0001)
        assertEquals("-9 መዓልቲ", FormatUtils.formatDays(debt9.balanceDays, showPlusSign = true))

        // Positive savings formatting
        val savings = memberWith(1_000L, 15_000L, taken = 4_000L).computeProfileSummary()
        assertEquals(10_000L, savings.balance)
        assertEquals(10.0, savings.balanceDays, 0.0001)
        assertEquals("+10 መዓልቲ", FormatUtils.formatDays(savings.balanceDays, showPlusSign = true))

        // Fractional day check
        val halfDay = memberWith(1_000L, 1_500L).computeProfileSummary()
        assertEquals(1.5, halfDay.paidDays, 0.0001)
        assertEquals(1, halfDay.serviceFeeCycles)
        assertEquals(500L, halfDay.netSavings)
        assertEquals("+0.5 መዓልቲ", FormatUtils.formatDays(halfDay.balanceDays, showPlusSign = true))
    }

    @Test
    fun daySnapshotShowsCumulativeRemainingBalanceAndDaysAtEachDay() {
        val sample = EqubMember.seedSampleMember() // daily 10,000, taken 150,000, d1=20k, d2=10k, d3=10k

        val snap1 = sample.computeDaySnapshot(1)
        assertEquals(20_000L, snap1.dayAmount)
        assertEquals(20_000L, snap1.summary.totalCollected)
        assertEquals(1, snap1.summary.serviceFeeCycles)
        assertEquals(10_000L, snap1.summary.serviceFee)
        assertEquals(10_000L, snap1.summary.netSavings)
        assertEquals(-140_000L, snap1.summary.balance)
        assertEquals(-14.0, snap1.summary.balanceDays, 0.0001)
        assertEquals("-140,000", FormatUtils.formatSignedNumber(snap1.summary.balance, showPlusSign = true))
        assertEquals("-14 መ", FormatUtils.formatDaysShort(snap1.summary.balanceDays, showPlusSign = true))

        val snap2 = sample.computeDaySnapshot(2)
        assertEquals(10_000L, snap2.dayAmount)
        assertEquals(30_000L, snap2.summary.totalCollected)
        assertEquals(10_000L, snap2.summary.serviceFee)
        assertEquals(-130_000L, snap2.summary.balance)
        assertEquals(-13.0, snap2.summary.balanceDays, 0.0001)

        val snap3 = sample.computeDaySnapshot(3)
        assertEquals(40_000L, snap3.summary.totalCollected)
        assertEquals(-120_000L, snap3.summary.balance)
        assertEquals(-12.0, snap3.summary.balanceDays, 0.0001)
        assertEquals(sample.computeProfileSummary(), snap3.summary)

        // Preview paying day 4 = 10,000 before saving
        val preview4 = sample.computeDaySnapshot(4, overrideDayAmount = 10_000L)
        assertEquals(50_000L, preview4.summary.totalCollected)
        assertEquals(-110_000L, preview4.summary.balance)
        assertEquals(-11.0, preview4.summary.balanceDays, 0.0001)

        // overrideTaken on profile summary updates balance & days while keeping auto service fee
        val takenUpdated = sample.computeProfileSummary(overrideTaken = 20_000L)
        assertEquals(10_000L, takenUpdated.serviceFee)
        assertEquals(10_000L, takenUpdated.balance)
        assertEquals(1.0, takenUpdated.balanceDays, 0.0001)
        assertEquals(2.0, takenUpdated.displayDays, 0.0001)
        assertEquals("+10,000", FormatUtils.formatSignedNumber(takenUpdated.balance, showPlusSign = true))
        assertEquals("+2 መ", FormatUtils.formatDaysShort(takenUpdated.displayDays, showPlusSign = true))
    }

    @Test
    fun serviceFeeDayDetectionAndDisplayDaysFixZeroDayOnFirstPayment() {
        // John scenario from screenshot: daily 10,000, paid Day 1 = 10,000, taken = 0
        val john = EqubMember(
            serial = 2,
            name = "ጆን",
            memberId = "002",
            phone = "09112131415",
            dailyRate = 10_000L,
            days = mapOf(1 to 10_000L),
            taken = 0L
        )
        val summary = john.computeProfileSummary()
        assertEquals(0L, summary.balance)
        assertEquals(0.0, summary.balanceDays, 0.0001)
        assertEquals(1, summary.serviceFeeCycles)
        assertEquals(1.0, summary.displayDays, 0.0001)
        assertEquals("+1 መዓልቲ", FormatUtils.formatDays(summary.displayDays, showPlusSign = true))

        val snap1 = john.computeDaySnapshot(1)
        assertTrue(snap1.isServiceFeeDay)
        assertEquals(1, snap1.serviceFeeCyclesDeducted)
        assertEquals("+1 መ", FormatUtils.formatDaysShort(snap1.summary.displayDays, showPlusSign = true))

        // Alem scenario: Day 1 triggers fee (-13), Day 2 does not (-12), Day 3 does not (-11)
        val alem = EqubMember.seedSampleMember()
        val a1 = alem.computeDaySnapshot(1)
        val a2 = alem.computeDaySnapshot(2)
        val a3 = alem.computeDaySnapshot(3)
        assertTrue(a1.isServiceFeeDay)
        assertEquals(-13.0, a1.summary.displayDays, 0.0001)
        assertFalse(a2.isServiceFeeDay)
        assertEquals(-12.0, a2.summary.displayDays, 0.0001)
        assertFalse(a3.isServiceFeeDay)
        assertEquals(-11.0, a3.summary.displayDays, 0.0001)

        // 31-day exact daily payments: Day 1 and Day 31 trigger service fee
        val fullDays = (1..31).associateWith { 1_000L }
        val m31 = EqubMember(
            serial = 3,
            name = "ተስፋ",
            memberId = "003",
            phone = "0911000003",
            dailyRate = 1_000L,
            days = fullDays,
            taken = 0L
        )
        assertTrue(m31.computeDaySnapshot(1).isServiceFeeDay)
        assertFalse(m31.computeDaySnapshot(30).isServiceFeeDay)
        val snap31 = m31.computeDaySnapshot(31)
        assertTrue(snap31.isServiceFeeDay)
        assertEquals(1, snap31.serviceFeeCyclesDeducted)
        assertEquals(2, snap31.summary.serviceFeeCycles)
        assertEquals(31.0, snap31.summary.displayDays, 0.0001)

        // 60-day screenshot scenario (John): collected 600,000, taken 600,000, service fee 20,000 (2 cycles)
        val john60 = EqubMember(
            serial = 2,
            name = "ጆን",
            memberId = "002",
            phone = "09112131415",
            dailyRate = 10_000L,
            days = (1..60).associateWith { 10_000L },
            taken = 600_000L
        )
        val s60 = john60.computeProfileSummary()
        assertEquals(600_000L, s60.totalCollected)
        assertEquals(2, s60.serviceFeeCycles)
        assertEquals(20_000L, s60.serviceFee)
        assertEquals(580_000L, s60.netSavings)
        assertEquals(580_000L, s60.netAmountTaken)
        assertEquals(580_000L, john60.effectiveTaken)
        assertEquals(580_000L, EqubViewModel.computeSummary(listOf(john60)).totalTaken)
        assertEquals(-20_000L, s60.balance)
        assertEquals(0L, s60.displayBalance)
        assertEquals(0.0, s60.displayDays, 0.0001)
        assertEquals("0 ብር", FormatUtils.formatBirr(s60.displayBalance, showPlusSign = true))
        assertEquals("0 መዓልቲ", FormatUtils.formatDays(s60.displayDays, showPlusSign = true))
        // Day 60 cell snapshot keeps its existing balance (-20,000), displayDays (0 መ), and cellDays (-1 መ)
        val snap60 = john60.computeDaySnapshot(60)
        assertEquals(-20_000L, snap60.summary.balance)
        assertEquals(0.0, snap60.summary.displayDays, 0.0001)
        assertEquals(-1.0, snap60.cellDays, 0.0001)
        assertEquals("-60 መ", FormatUtils.formatDaysShort(john60.computeDaySnapshot(1).cellDays, showPlusSign = true))
        assertEquals("-59 መ", FormatUtils.formatDaysShort(john60.computeDaySnapshot(2).cellDays, showPlusSign = true))
        assertEquals("-31 መ", FormatUtils.formatDaysShort(john60.computeDaySnapshot(30).cellDays, showPlusSign = true))
        assertEquals("-30 መ", FormatUtils.formatDaysShort(john60.computeDaySnapshot(31).cellDays, showPlusSign = true))
        assertEquals("-2 መ", FormatUtils.formatDaysShort(john60.computeDaySnapshot(59).cellDays, showPlusSign = true))
        assertEquals("-1 መ", FormatUtils.formatDaysShort(snap60.cellDays, showPlusSign = true))

        // 30-day savings screenshot scenario (taken = 0): +1 መ through +30 መ unchanged
        val johnSavings30 = john60.copy(days = (1..30).associateWith { 10_000L }, taken = 0L)
        assertEquals("+1 መ", FormatUtils.formatDaysShort(johnSavings30.computeDaySnapshot(1).cellDays, showPlusSign = true))
        assertEquals("+2 መ", FormatUtils.formatDaysShort(johnSavings30.computeDaySnapshot(2).cellDays, showPlusSign = true))
        assertEquals("+30 መ", FormatUtils.formatDaysShort(johnSavings30.computeDaySnapshot(30).cellDays, showPlusSign = true))

        // 120-day screenshot scenario (John): Home, Summary, and Profile all agree on 0 Birr and 40,000 service fee
        val john120 = EqubMember(
            serial = 1,
            name = "ጆን",
            memberId = "001",
            phone = "09112131415",
            dailyRate = 10_000L,
            days = (1..120).associateWith { 10_000L },
            taken = 1_200_000L,
            serviceFee = 30_000L // stale stored value must be ignored in favor of 30-day auto fee
        )
        val p120 = john120.computeProfileSummary()
        val home120 = EqubViewModel.computeSummary(listOf(john120))
        assertEquals(40_000L, john120.effectiveServiceFee)
        assertEquals(p120.serviceFee, home120.totalServiceFee)
        assertEquals(0L, john120.balance)
        assertEquals(p120.displayBalance, home120.netBalance)
        assertEquals(0L, home120.netBalance)
        assertEquals(1, home120.zeroCount)
        assertEquals(0, home120.negativeCount)
    }
}



