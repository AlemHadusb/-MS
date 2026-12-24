package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.security.FormatUtils
import com.squareup.moshi.JsonClass

data class CustomerProfileSummary(
    val dailyPayment: Long,
    val totalCollected: Long,
    val paidDays: Double,
    val serviceFeeCycles: Int,
    val serviceFee: Long,
    val netSavings: Long,
    val amountTaken: Long,
    val balance: Long,
    val balanceDays: Double
) {
    /** Total days including deducted service fee days (fixes 0 -> +1 on Day 1 service fee). */
    val displayDays: Double
        get() = balanceDays + serviceFeeCycles.toDouble()

    /** Balance in Birr including service fee days so top Balance matches displayDays. */
    val displayBalance: Long
        get() = totalCollected - amountTaken

    /** Net amount taken by the member after deducting automatic service fee. */
    val netAmountTaken: Long
        get() = (amountTaken - serviceFee).coerceAtLeast(0L)
}

data class DayLedgerSnapshot(
    val day: Int,
    val dayAmount: Long,
    val summary: CustomerProfileSummary,
    val serviceFeeCyclesDeducted: Int = 0
) {
    val isServiceFeeDay: Boolean
        get() = serviceFeeCyclesDeducted > 0

    /**
     * Signed day counter for per-day cells and day detail cards:
     * - Savings (taken == 0 or collected > taken): +1, +2, ..., +N
     * - Debt (taken > 0 and collected <= taken): -N, ..., -2, -1
     *   (e.g., 60 days taken at 10,000/day shows መ-1 as -60 መ down to መ-60 as -1 መ).
     */
    val cellDays: Double
        get() = if (summary.amountTaken > 0L && summary.displayDays <= 0.0) {
            summary.displayDays - 1.0
        } else {
            summary.displayDays
        }
}

@Entity(
    tableName = "members",
    indices = [
        Index(value = ["memberId"], unique = true),
        Index(value = ["serial"], unique = true)
    ]
)
@JsonClass(generateAdapter = true)
data class EqubMember(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val serial: Int,
    val name: String,
    val memberId: String,
    val phone: String,
    val dailyRate: Long,
    val days: Map<Int, Long> = emptyMap(),
    val dayTimestamps: Map<Int, Long> = emptyMap(),
    val taken: Long = 0L,
    val serviceFee: Long = 0L,
    val cycleStartMillis: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val collected: Long
        get() = days.entries
            .filter { it.key in 1..CYCLE_DAYS && it.value > 0L }
            .sumOf { it.value }

    fun collectedOnDay(referenceMillis: Long = System.currentTimeMillis()): Long {
        return days.entries
            .filter { (day, amount) ->
                day in 1..CYCLE_DAYS && amount > 0L &&
                    FormatUtils.isSameCalendarDay(dayTimestamps[day] ?: 0L, referenceMillis)
            }
            .sumOf { it.value }
    }

    fun hasPaidToday(
        referenceMillis: Long = System.currentTimeMillis(),
        todayLogs: List<PaymentLog> = emptyList()
    ): Boolean {
        if (collectedOnDay(referenceMillis) > 0L) return true
        return todayLogs.any { log ->
            FormatUtils.isSameCalendarDay(log.timestamp, referenceMillis) &&
                (log.memberDbId == id || log.memberId.equals(memberId, ignoreCase = true)) &&
                (days[log.day] ?: 0L) > 0L
        }
    }

    /** Automatic 30-day cycle service fee used consistently across every screen and export. */
    val effectiveServiceFee: Long
        get() = computeProfileSummary().serviceFee

    /** Net amount taken displayed across screens: raw taken minus automatic service fee. */
    val effectiveTaken: Long
        get() = computeProfileSummary().netAmountTaken

    /** Balance in Birr (total collected - amount taken), matching Customer Profile displayBalance. */
    val balance: Long
        get() = collected - taken

    val paidDaysCount: Int
        get() = days.count { it.key in 1..CYCLE_DAYS && it.value > 0L }

    fun nextEmptyDay(): Int {
        for (day in 1..CYCLE_DAYS) {
            if ((days[day] ?: 0L) <= 0L) {
                return day
            }
        }
        return CYCLE_DAYS
    }

    fun effectiveStartJdn(referenceMillis: Long = System.currentTimeMillis()): Int {
        if (cycleStartMillis > 0L) {
            return FormatUtils.jdnFromTimestamp(cycleStartMillis)
        }
        val firstTsEntry = dayTimestamps.entries
            .filter { it.key in 1..CYCLE_DAYS && it.value > 0L }
            .minByOrNull { it.key }
        if (firstTsEntry != null) {
            return FormatUtils.jdnFromTimestamp(firstTsEntry.value) - (firstTsEntry.key - 1)
        }
        val todayJdn = FormatUtils.jdnFromTimestamp(referenceMillis)
        val firstEmpty = nextEmptyDay()
        return todayJdn - (firstEmpty - 1).coerceAtLeast(0)
    }

    fun jdnForEqubDay(day: Int, referenceMillis: Long = System.currentTimeMillis()): Int {
        return effectiveStartJdn(referenceMillis) + (day - 1)
    }

    fun equbDayForJdn(jdn: Int, referenceMillis: Long = System.currentTimeMillis()): Int? {
        val diff = jdn - effectiveStartJdn(referenceMillis) + 1
        return if (diff in 1..CYCLE_DAYS) diff else null
    }

    /**
     * Customer Profile calculation using the automatic 30-day cycle Service Fee rule:
     * Day 1, Day 31, Day 61, etc. go to Service Fee automatically.
     */
    fun computeProfileSummary(overrideTaken: Long? = null): CustomerProfileSummary {
        return computeSummaryForCollected(
            dailyPayment = dailyRate,
            totalCollected = collected,
            amountTaken = overrideTaken ?: taken
        )
    }

    /**
     * Cumulative snapshot up to [targetDay] (inclusive), showing remaining balance and
     * remaining days as of that specific day under the automatic 30-day Service Fee rule.
     */
    fun computeDaySnapshot(
        targetDay: Int,
        overrideDayAmount: Long? = null
    ): DayLedgerSnapshot {
        val clampedDay = targetDay.coerceIn(1, CYCLE_DAYS)
        val effectiveDayAmount = (overrideDayAmount ?: days[clampedDay] ?: 0L).coerceAtLeast(0L)
        val priorCollected = days.entries
            .filter { it.key in 1 until clampedDay && it.value > 0L }
            .sumOf { it.value }
        val cumulativeCollected = priorCollected + effectiveDayAmount
        val priorSummary = computeSummaryForCollected(
            dailyPayment = dailyRate,
            totalCollected = priorCollected,
            amountTaken = taken
        )
        val summary = computeSummaryForCollected(
            dailyPayment = dailyRate,
            totalCollected = cumulativeCollected,
            amountTaken = taken
        )
        val deductedOnThisDay = (summary.serviceFeeCycles - priorSummary.serviceFeeCycles).coerceAtLeast(0)
        return DayLedgerSnapshot(
            day = clampedDay,
            dayAmount = effectiveDayAmount,
            summary = summary,
            serviceFeeCyclesDeducted = deductedOnThisDay
        )
    }

    companion object {
        const val CYCLE_DAYS = 365
        const val SERVICE_FEE_CYCLE_DAYS = 30

        fun computeSummaryForCollected(
            dailyPayment: Long,
            totalCollected: Long,
            amountTaken: Long
        ): CustomerProfileSummary {
            val safeDaily = dailyPayment.coerceAtLeast(0L)
            val safeCollected = totalCollected.coerceAtLeast(0L)
            val safeTaken = amountTaken.coerceAtLeast(0L)

            if (safeDaily <= 0L) {
                val net = safeCollected
                val bal = net - safeTaken
                return CustomerProfileSummary(
                    dailyPayment = 0L,
                    totalCollected = safeCollected,
                    paidDays = 0.0,
                    serviceFeeCycles = 0,
                    serviceFee = 0L,
                    netSavings = net,
                    amountTaken = safeTaken,
                    balance = bal,
                    balanceDays = 0.0
                )
            }

            val paidDays = safeCollected.toDouble() / safeDaily.toDouble()
            val cycleAmount = safeDaily * SERVICE_FEE_CYCLE_DAYS.toLong()
            val serviceFeeCycles = if (safeCollected > 0L) {
                // Exact integer equivalent of ceil(paidDays / 30.0) without floating-point drift
                ((safeCollected + cycleAmount - 1L) / cycleAmount).toInt()
            } else {
                0
            }
            val computedServiceFee = serviceFeeCycles * safeDaily
            val netSavings = safeCollected - computedServiceFee
            val signedBalance = netSavings - safeTaken
            val balanceDays = signedBalance.toDouble() / safeDaily.toDouble()

            return CustomerProfileSummary(
                dailyPayment = safeDaily,
                totalCollected = safeCollected,
                paidDays = paidDays,
                serviceFeeCycles = serviceFeeCycles,
                serviceFee = computedServiceFee,
                netSavings = netSavings,
                amountTaken = safeTaken,
                balance = signedBalance,
                balanceDays = balanceDays
            )
        }

        fun seedSampleMember(): EqubMember = EqubMember(
            serial = 1,
            name = "ኣለም ሓዱሽ",
            memberId = "001",
            phone = "0985005583",
            dailyRate = 10_000L,
            days = mapOf(
                1 to 20_000L,
                2 to 10_000L,
                3 to 10_000L
            ),
            taken = 150_000L,
            serviceFee = 20_000L
        )
    }
}

data class EqubSummary(
    val totalMembers: Int = 0,
    val todayIncome: Long = 0L,
    val totalCollected: Long = 0L,
    val totalTaken: Long = 0L,
    val totalServiceFee: Long = 0L,
    val netBalance: Long = 0L,
    val negativeCount: Int = 0,
    val positiveCount: Int = 0,
    val zeroCount: Int = 0
)

enum class MemberFilter {
    ALL,
    NEGATIVE,
    POSITIVE,
    ZERO
}

enum class TodayPaymentFilter {
    ALL,
    PAID_TODAY,
    UNPAID_TODAY
}
