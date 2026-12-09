# 3. Business Rules and Formulas

All monetary values are stored in **paise** (`1 INR = 100 paise`) as `BIGINT` integers. Never use floating-point types for money.

## 3.1 Partner Share of the Pool
$$\text{Share \%} = \frac{\text{Partner Holding}}{\text{Total Pool}} \times 100$$
- **Partner Holding** = $\sum \text{Contributions} - \sum \text{Withdrawals}$
- **Total Pool** = $\sum \text{All Active Partner Holdings}$

## 3.2 Partner Available Balance
$$\text{Available Balance} = \text{Contributions} - \text{Withdrawals} - \text{Outstanding Principal Funded by Partner}$$

## 3.3 Simple Interest for a Loan
$$\text{Total Interest} = \frac{P \times r \times n}{100}$$
Where:
- $P$ = Principal in paise
- $r$ = Monthly interest rate in percent (e.g., `2.0` for 2% per month)
- $n$ = Tenure in months

### Repayment Types (Phase 1)
1. **`monthly_interest_principal_end`**:
   - Months $1 \dots n-1$: `interest_due_paise = round(P * r / 100)`, `principal_due_paise = 0`
   - Month $n$: `interest_due_paise = round(P * r / 100)`, `principal_due_paise = P`
2. **`emi` (Equal Monthly Installments)**:
   - $\text{Installment} = \frac{P + \text{Total Interest}}{n}$
   - Any rounding remainder in paise is added to the final installment so the schedule sums exactly to $P + \text{Total Interest}$.

## 3.4 Partner's Share of Interest on a Loan
$$\text{Partner Interest} = \text{Interest Received} \times \frac{\text{Amount Funded by Partner}}{\text{Loan Principal}}$$

## 3.5 Customer Rating Score (0 to 100) — Phase 2
$$\text{Score} = 50 \times \text{OnTimeRatio} + 20 \times \left(1 - \frac{\min(\text{AvgDelayDays}, 30)}{30}\right) + 20 \times (1 - \text{MissedRatio}) + 10 \times \frac{\min(\text{LoansCompleted}, 5)}{5}$$

| Score | Label | Repeat Loan Guidance |
|---|---|---|
| **85–100** | `Excellent` | Eligible, up to **1.5×** the last loan |
| **70–84** | `Good` | Eligible, up to **1.2×** the last loan |
| **50–69** | `Average` | Eligible at the **same amount**, owner approval needed |
| **< 50** | `Risky` | **Not eligible** without owner override |

- **Override Rule:** A loan overdue by **> 90 days** forces the label to `Risky` regardless of score.
- **New Customer:** No completed loans $\rightarrow$ displays `"Not rated"` instead of a score.
- **Configurable:** Weights are stored in `settings` and can be adjusted by the owner.

## 3.6 Operational Rules
1. **Funding Limit:** A loan cannot exceed the funding partner's available balance (or each partner's available balance in a split loan).
2. **Payment Allocation Order:** A payment is applied in strict order:
   1. Overdue interest
   2. Current interest
   3. Principal
3. **On-Time vs. Late vs. Missed:**
   - **On-time:** Paid on or before `due_date`.
   - **Minor delay:** 1–3 days late (counts in `AvgDelayDays`, not as a miss).
   - **Missed installment:** Unpaid > 7 days after `due_date`.
4. **Withdrawals:** Allowed only up to the partner's `Available Balance`.
5. **Reversals:** Payments are never hard-deleted; reversing sets `reversed = true` and restores balances/totals, logging both entries in `audit_logs`.
