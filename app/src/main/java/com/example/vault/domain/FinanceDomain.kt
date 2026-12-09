package com.example.vault.domain

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToLong
import kotlin.math.pow

/**
 * All monetary values are stored as integer paise (1 INR = 100 paise).
 * Never use floating-point numbers for money storage.
 */
object MoneyFormatter {
    fun formatPaise(paise: Long, includeSymbol: Boolean = true, alwaysShowPaise: Boolean = false): String {
        val isNegative = paise < 0
        val absPaise = kotlin.math.abs(paise)
        val rupees = absPaise / 100
        val remPaise = absPaise % 100
        val groupedRupees = formatIndianGrouping(rupees)
        val prefix = if (isNegative) "-" else ""
        val symbol = if (includeSymbol) "₹" else ""
        return if (remPaise == 0L && !alwaysShowPaise) {
            "$prefix$symbol$groupedRupees"
        } else {
            val paiseStr = remPaise.toString().padStart(2, '0')
            "$prefix$symbol$groupedRupees.$paiseStr"
        }
    }

    private fun formatIndianGrouping(value: Long): String {
        val str = value.toString()
        if (str.length <= 3) return str
        val lastThree = str.takeLast(3)
        val rest = str.dropLast(3)
        val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
        return "$groupedRest,$lastThree"
    }

    fun rupeesToPaise(rupees: Long): Long = rupees * 100L
}

enum class RepaymentType {
    MONTHLY_INTEREST_PRINCIPAL_END,
    EMI
}

enum class PartnerTxType {
    CONTRIBUTION,
    WITHDRAWAL
}

enum class PaymentMode {
    CASH,
    UPI,
    BANK
}

enum class InstallmentStatus {
    PENDING,
    PARTIAL,
    PAID,
    OVERDUE
}

enum class LoanStatus {
    ACTIVE,
    CLOSED,
    DEFAULTED
}

data class ScheduledInstallment(
    val installmentNo: Int,
    val dueDateIso: String,
    val principalDuePaise: Long,
    val interestDuePaise: Long
) {
    val totalDuePaise: Long get() = principalDuePaise + interestDuePaise
}

data class PartnerShareSlice(
    val partnerId: String,
    val partnerName: String,
    val holdingPaise: Long,
    val sharePercent: Double,
    val sweepAngleDegrees: Float
)

object FinanceCalculator {

    /**
     * Share % = (Partner Holding / Total Pool) * 100
     */
    fun sharePercent(partnerHoldingPaise: Long, totalPoolPaise: Long): Double {
        if (totalPoolPaise <= 0L) return 0.0
        return (partnerHoldingPaise.toDouble() / totalPoolPaise.toDouble()) * 100.0
    }

    /**
     * Calculates proportional pie chart slices for all partners using integer paise.
     * Example: 40 partners with ₹1,00,000 (1,00,00,000 paise) each -> 2.50% (9.0° each), total 360.0°.
     */
    fun calculatePartnerShareSlices(
        partnerHoldings: List<Triple<String, String, Long>>
    ): List<PartnerShareSlice> {
        val positive = partnerHoldings.filter { it.third > 0L }
        val totalPoolPaise = positive.sumOf { it.third }
        if (totalPoolPaise <= 0L) return emptyList()

        var accumulatedSweep = 0f
        return positive.mapIndexed { index, (id, name, holdingPaise) ->
            val pct = sharePercent(holdingPaise, totalPoolPaise)
            val sweep = if (index == positive.lastIndex) {
                (360f - accumulatedSweep).coerceAtLeast(0f)
            } else {
                val raw = ((holdingPaise.toDouble() / totalPoolPaise.toDouble()) * 360.0).toFloat()
                accumulatedSweep += raw
                raw
            }
            PartnerShareSlice(
                partnerId = id,
                partnerName = name,
                holdingPaise = holdingPaise,
                sharePercent = pct,
                sweepAngleDegrees = sweep
            )
        }
    }

    /**
     * Available = Contributions - Withdrawals - Outstanding Principal Funded
     */
    fun availableBalancePaise(
        contributionsPaise: Long,
        withdrawalsPaise: Long,
        outstandingPrincipalFundedPaise: Long
    ): Long {
        return contributionsPaise - withdrawalsPaise - outstandingPrincipalFundedPaise
    }

    /**
     * Simple Interest: Total Interest = (P * r * n) / 100
     */
    fun totalSimpleInterestPaise(
        principalPaise: Long,
        ratePercentMonthly: Double,
        tenureMonths: Int
    ): Long {
        if (principalPaise <= 0L || tenureMonths <= 0) return 0L
        return ((principalPaise.toDouble() * ratePercentMonthly * tenureMonths) / 100.0).roundToLong()
    }

    /**
     * Partner's share of interest on a loan:
     * Partner Interest = Interest Received * (Amount Funded by Partner / Loan Principal)
     */
    fun partnerInterestSharePaise(
        interestReceivedPaise: Long,
        partnerFundedPaise: Long,
        loanPrincipalPaise: Long
    ): Long {
        if (loanPrincipalPaise <= 0L) return 0L
        return ((interestReceivedPaise.toDouble() * partnerFundedPaise.toDouble()) / loanPrincipalPaise.toDouble()).roundToLong()
    }

    /**
     * Generates the full repayment schedule on loan creation.
     */
    fun generateSchedule(
        principalPaise: Long,
        ratePercentMonthly: Double,
        tenureMonths: Int,
        startDateIso: String,
        repaymentType: RepaymentType
    ): List<ScheduledInstallment> {
        require(principalPaise > 0L) { "Principal must be positive" }
        require(tenureMonths > 0) { "Tenure must be at least 1 month" }

        require(ratePercentMonthly.isFinite() && ratePercentMonthly >= 0.0) {
            "Monthly interest rate must be a finite, non-negative value"
        }

        val schedule = mutableListOf<ScheduledInstallment>()

        when (repaymentType) {
            RepaymentType.MONTHLY_INTEREST_PRINCIPAL_END -> {
                val monthlyInterest = ((principalPaise.toDouble() * ratePercentMonthly) / 100.0).roundToLong()
                for (i in 1..tenureMonths) {
                    val isLast = i == tenureMonths
                    val principalDue = if (isLast) principalPaise else 0L
                    schedule.add(
                        ScheduledInstallment(
                            installmentNo = i,
                            dueDateIso = addMonthsIso(startDateIso, i),
                            principalDuePaise = principalDue,
                            interestDuePaise = monthlyInterest
                        )
                    )
                }
            }
            RepaymentType.EMI -> {
                val monthlyRate = ratePercentMonthly / 100.0
                val regularInstallment = if (monthlyRate == 0.0) {
                    (principalPaise / tenureMonths).toDouble()
                } else {
                    val discountFactor = (1.0 + monthlyRate).pow(-tenureMonths)
                    (principalPaise.toDouble() * monthlyRate) / (1.0 - discountFactor)
                }
                require(regularInstallment.isFinite() && regularInstallment <= Long.MAX_VALUE.toDouble()) {
                    "Calculated EMI is outside the supported amount range"
                }
                val regularInstallmentPaise = regularInstallment.roundToLong()
                var outstandingPrincipalPaise = principalPaise

                for (i in 1..tenureMonths) {
                    val isLast = i == tenureMonths
                    val interestDue = (outstandingPrincipalPaise.toDouble() * monthlyRate).roundToLong()
                        .coerceIn(0L, outstandingPrincipalPaise)
                    val principalDue = if (isLast) {
                        outstandingPrincipalPaise
                    } else {
                        (regularInstallmentPaise - interestDue).coerceIn(0L, outstandingPrincipalPaise)
                    }
                    outstandingPrincipalPaise -= principalDue
                    schedule.add(
                        ScheduledInstallment(
                            installmentNo = i,
                            dueDateIso = addMonthsIso(startDateIso, i),
                            principalDuePaise = principalDue,
                            interestDuePaise = interestDue
                        )
                    )
                }
            }
        }
        return schedule
    }

    /**
     * Payment allocation order:
     * 1. Overdue interest
     * 2. Current interest
     * 3. Principal
     */
    data class PaymentAllocation(
        val toOverdueInterestPaise: Long,
        val toCurrentInterestPaise: Long,
        val toPrincipalPaise: Long,
        val unallocatedPaise: Long
    )

    fun allocatePayment(
        paymentPaise: Long,
        overdueInterestDuePaise: Long,
        currentInterestDuePaise: Long,
        principalDuePaise: Long
    ): PaymentAllocation {
        var remaining = paymentPaise.coerceAtLeast(0L)

        val toOverdue = minOf(remaining, overdueInterestDuePaise.coerceAtLeast(0L))
        remaining -= toOverdue

        val toCurrent = minOf(remaining, currentInterestDuePaise.coerceAtLeast(0L))
        remaining -= toCurrent

        val toPrincipal = minOf(remaining, principalDuePaise.coerceAtLeast(0L))
        remaining -= toPrincipal

        return PaymentAllocation(
            toOverdueInterestPaise = toOverdue,
            toCurrentInterestPaise = toCurrent,
            toPrincipalPaise = toPrincipal,
            unallocatedPaise = remaining
        )
    }

    private fun addMonthsIso(isoDate: String, monthsToAdd: Int): String {
        val parts = isoDate.split("-")
        if (parts.size != 3) return isoDate
        val year = parts[0].toIntOrNull() ?: return isoDate
        val month = parts[1].toIntOrNull() ?: return isoDate
        val day = parts[2].toIntOrNull() ?: return isoDate

        val totalMonths = (year * 12 + (month - 1)) + monthsToAdd
        val newYear = totalMonths / 12
        val newMonth = (totalMonths % 12) + 1
        val maxDay = when (newMonth) {
            2 -> if (newYear % 4 == 0 && (newYear % 100 != 0 || newYear % 400 == 0)) 29 else 28
            4, 6, 9, 11 -> 30
            else -> 31
        }
        val clampedDay = day.coerceAtMost(maxDay)
        return "${newYear.toString().padStart(4, '0')}-${newMonth.toString().padStart(2, '0')}-${clampedDay.toString().padStart(2, '0')}"
    }
}
