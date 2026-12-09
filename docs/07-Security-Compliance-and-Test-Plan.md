# 7. Security, Compliance & Test Plan

## 7.1 Security Controls

| Area | Control |
|---|---|
| **Access** | Email whitelist; server verifies Firebase ID token and checks `role` on every request. |
| **Transport & Storage** | HTTPS only; database and file storage encrypted at rest. |
| **App** | Biometric/PIN lock on open; 5-minute background auto-lock; `FLAG_SECURE` (screenshots disabled) on money screens. |
| **Data Integrity** | Payments are reversed (`reversed = true`), never deleted; `audit_logs` is write-only. |
| **Backups** | Daily database backup stored separately, with monthly restore tests. |
| **Secrets** | API keys and DB credentials live in server environment variables, never in the Android app. |
| **AI (Phase 3)** | Read-only function calling only; cannot mutate data. |

## 7.2 Compliance Checklist (Verify with Lawyer / CA Before Launch)
1. **Tamil Nadu Money Lenders Act, 1957:** Confirm whether a money-lending licence is required.
2. **RBI / Chit Funds Act, 1982 / BUDS Act, 2019:** Confirm how partnership agreements should be structured for pooled partner capital.
3. **Interest & Recovery:** Confirm statutory limits on interest rates and permissible recovery practices.
4. **DPDP Act, 2023:** Collect only necessary customer personal data/ID proofs, store securely, and delete when no longer required.
5. **Taxation:** Confirm tax treatment of interest income and partner profit sharing.

## 7.3 Test Plan & Key Test Cases

| ID | Case | Expected Result |
|---|---|---|
| **TC-01** | Sign in with a non-whitelisted Google account | Access denied, no data returned |
| **TC-02** | Create a loan above the partner's available balance | Blocked with a clear message |
| **TC-03** | Loan of ₹1,00,000 at 2% monthly for 10 months | Total interest ₹20,000; schedule sums correctly |
| **TC-04** | Pay an installment 5 days late | `days_late` shows 5; customer average delay updates |
| **TC-05** | Reverse a payment | Balance and totals return to earlier values; audit log holds both entries |
| **TC-06** | Customer with 10/10 on-time payments and 3 completed loans | Score `96`, label `Excellent` |
| **TC-07** | Loan overdue 95 days | Label `Risky` regardless of score |
| **TC-08** | Partner user opens another partner's profile (Phase 4) | Request refused by server (`403 Forbidden`) |
