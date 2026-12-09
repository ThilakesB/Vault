# 2. Software Requirements Specification (SRS)

## 2.1 Phase 1: Owner-Only MVP
The only user in Phase 1 is the **Owner**. Every user record stores a `role` (`owner`, `partner`, `staff`) from day one so Phase 4 roles can be added without rebuilding.

### Authentication (`AUTH`)
| ID | Requirement |
|---|---|
| **AUTH-01** | Sign in with Google via Firebase Authentication. |
| **AUTH-02** | Only email addresses on an owner whitelist can enter; any other Google account sees an Access Denied screen. |
| **AUTH-03** | After sign-in, require fingerprint (BiometricPrompt) or PIN lock on every app open. |
| **AUTH-04** | Session auto-locks after 5 minutes in the background. |
| **AUTH-05** | User can sign out from Settings. |

### Dashboard (`DASH`)
| ID | Requirement |
|---|---|
| **DASH-01** | Show total pooled capital (sum of all partner contributions minus withdrawals). |
| **DASH-02** | Show total lent out, available to lend, and utilization % (lent / pool). |
| **DASH-03** | Show interest earned (received), expected (scheduled, not yet due), and overdue. |
| **DASH-04** | Show counts of active loans, completed loans, and overdue loans. |
| **DASH-05** | Show a monthly interest-earned bar chart for the last 12 months. |
| **DASH-06** | Show a list of today's dues and overdue payments; tapping opens the loan. |
| **DASH-07** | All numbers use Indian grouping (`1,00,000`) and the rupee sign (`₹`). |

### Partners (`PART`)
| ID | Requirement |
|---|---|
| **PART-01** | Create, edit, and deactivate a partner: name, phone, photo, address, joining date, notes. |
| **PART-02** | Record contributions and withdrawals for a partner, each with date and note. |
| **PART-03** | Partner list shows photo, name, share %, and available balance, with search by name. |
| **PART-04** | Partner list can be sorted by holding, available balance, or number of customers. |
| **PART-05** | Partner profile shows holding, share %, amount lent, available balance, loans given, customer count, interest earned/expected, and overdue amount. |
| **PART-06** | Partner profile lists that partner's customers with name, outstanding amount, and status (`active`, `completed`, `overdue`). |
| **PART-07** | Tapping a customer in a partner profile opens the customer profile. |
| **PART-08** | A partner cannot lend more than their available balance; the app blocks or warns on creating such a loan. |

### Customers (`CUST`)
| ID | Requirement |
|---|---|
| **CUST-01** | Create, edit, and archive a customer: name, phone, address, photo, ID proof image, optional guarantor. |
| **CUST-02** | Customer profile shows all loans with amount, rate, tenure, dates, and status. |
| **CUST-03** | Customer profile shows every payment with due date, paid date, amount, and days late. |
| **CUST-04** | Customer profile shows total interest paid, outstanding principal, and funding partner(s). |
| **CUST-05** | Search customers by name or phone. |

### Loans (`LOAN`)
| ID | Requirement |
|---|---|
| **LOAN-01** | Create a loan: customer, funding partner (one or split across several), principal, interest rate, tenure, start date, repayment type. |
| **LOAN-02** | Repayment types in Phase 1: `monthly_interest_principal_end` (monthly interest with principal at end) and `emi` (equal monthly installments). |
| **LOAN-03** | On creation, generate the full repayment schedule with a due date and amount for each installment. |
| **LOAN-04** | Close a loan when principal and all interest are paid, and store a closing summary. |
| **LOAN-05** | Partner available balance reduces when a loan is created and increases as principal is repaid. |

### Payments (`PAY`)
| ID | Requirement |
|---|---|
| **PAY-01** | Record a payment against an installment: date, amount, mode (`cash`, `upi`, `bank`), note. |
| **PAY-02** | Support partial and late payments; the remaining amount stays due. |
| **PAY-03** | An installment past its due date and unpaid is marked `overdue` automatically. |
| **PAY-04** | A recorded payment can be corrected or reversed (never hard-deleted), and the change is kept in the audit log. |

### Settings & Logs (`SET`)
| ID | Requirement |
|---|---|
| **SET-01** | Every create, edit, and delete on money data writes an audit log entry with user, time, and old/new values. |
| **SET-02** | Owner can export all data as a backup file. |
| **SET-03** | Language toggle between English and Tamil (labels only in Phase 1). |

---

## 2.2 Non-Functional Requirements

| ID | Category | Requirement |
|---|---|---|
| **NFR-01** | Performance | Dashboard and profiles open in < 3 seconds on a mid-range Android phone over 4G. |
| **NFR-02** | Usability | Any key figure reachable within 2 taps; minimum text size `16sp`; high contrast. |
| **NFR-03** | Security | All traffic over HTTPS; data encrypted at rest; server checks role on every request. |
| **NFR-04** | Reliability | Daily automatic backup, restorable within 1 hour. |
| **NFR-05** | Offline | Previously loaded data viewable offline; edits require a connection in Phase 1. |
| **NFR-06** | Compatibility | Android 8.0 (API 26) and above. |
| **NFR-07** | Accuracy | Money stored as integers in **paise** (`BIGINT`), never floating-point numbers. |
| **NFR-08** | Maintainability | Modular code with automated unit tests for all money calculations. |

---

## 2.3 Phase 1 Acceptance Criteria
1. Only a whitelisted Google account can sign in; another account is rejected.
2. All 40 partners can be added, each with a contribution, and the dashboard pool equals the sum of contributions.
3. A loan of ₹50,000 from a partner with ₹1,00,000 available reduces that partner's available balance to ₹50,000.
4. A loan cannot be created above a partner's available balance.
5. Recording a late payment shows the correct `days_late` on the customer profile.
6. Dashboard interest earned equals the sum of interest portions of all recorded payments.
7. Closing the app and reopening it asks for fingerprint or PIN.

---

## 2.4 Phases 2 to 4 Requirements

### Phase 2: Rating, Reminders & Reports
- **RATE-01:** Compute a 0–100 score for every customer from payment history.
- **RATE-02:** Show label (`Excellent`, `Good`, `Average`, `Risky`) as a colour badge on customer list and profile.
- **RATE-03:** Show "Eligible for a new loan?" with suggested max amount after a loan closes.
- **RATE-04:** Owner can override a rating with a written reason, kept in the audit log.
- **REM-01:** Push notification (FCM) to owner each morning listing dues today and overdue loans.
- **REM-02:** One-tap WhatsApp or SMS reminder to a customer, pre-filled with amount and due date.
- **REP-01:** Partner statement as PDF (contributions, loans funded, interest earned, balance).
- **REP-02:** Customer statement as PDF (loans and full payment history).
- **REP-03:** Monthly profit report as PDF and Excel for the accountant.
- **REP-04:** Profit-sharing calculator that splits earned interest across partners by funded amount.

### Phase 3: AI Assistant
- **AI-01:** Chat screen where owner asks questions in English or Tamil (e.g., "Who is overdue this week?").
- **AI-02:** Assistant reads data only through approved read-only functions; never writes or deletes data.
- **AI-03:** Daily or weekly plain-language summary.
- **AI-04:** For repeat-loan questions, assistant explains the rating, naming exact facts behind the score.
- **AI-05:** Every assistant answer quoting a number links to the screen that shows it.
- **AI-06:** Voice input is optional and added last.

### Phase 4: Partner Access & Roles
- **ROLE-01:** Roles: `owner`, `partner`, `staff`; permissions enforced on the server.
- **ROLE-02:** Partner signs in with Google and sees only their own profile, share, loans, customers, and earnings.
- **ROLE-03:** Partners have read-only access; only owner or staff change data.
- **ROLE-04:** Staff can add customers and record payments, but cannot edit partner contributions or delete records.
- **ROLE-05:** Owner invites a partner or staff member by email and can revoke access at any time.
- **ROLE-06:** Customer details visible to a partner are limited to customers that partner funds.
