# 5. API Specification

- **Base Path:** `/api/v1`
- **Authentication:** Every request must include `Authorization: Bearer <Firebase ID token>`.
- **Format:** JSON; all monetary amounts are integers in **paise**.
- **Errors:** Standard HTTP status codes (`400`, `401`, `403`, `404`, `422`, `500`) with `{ "detail": "Short error message" }`.

## 5.1 Phase 1 Endpoints

| Area | Method & Endpoint | Purpose |
|---|---|---|
| **Auth** | `GET /me` | Return current user profile and `role` (`owner`, `partner`, `staff`). |
| **Dashboard** | `GET /dashboard` | Pool total, lent out, available, utilization %, interest earned/expected/overdue, loan counts, 12-month series, today's dues. |
| **Partners** | `GET /partners` | List partners with `holding_paise`, `share_percent`, `available_balance_paise`, `customer_count`. Supports `?search=` & `?sort=`. |
| **Partners** | `POST /partners` | Create a new partner. |
| **Partners** | `GET /partners/{id}` | Full partner profile, stats, customer list with status badges, and transaction history. |
| **Partners** | `PATCH /partners/{id}` | Edit partner details or deactivate (`status = 'inactive'`). |
| **Partners** | `POST /partners/{id}/transactions` | Record a `contribution` or `withdrawal` (validates withdrawal $\le$ available balance). |
| **Customers** | `GET /customers` | List and search customers (`?search=` by name or phone). |
| **Customers** | `POST /customers` | Create a customer. |
| **Customers** | `GET /customers/{id}` | Customer profile with loans, payment timeline, `days_late`, total interest paid, outstanding principal. |
| **Loans** | `POST /loans` | Create a loan, validate partner available balance(s), and auto-generate installment schedule. |
| **Loans** | `GET /loans/{id}` | Loan details with full installment schedule. |
| **Loans** | `POST /loans/{id}/close` | Close a loan when principal and all interest are paid; stores closing summary. |
| **Payments** | `POST /installments/{id}/payments` | Record a payment (`paid_on`, `amount_paise`, `mode`, `note`). |
| **Payments** | `POST /payments/{id}/reverse` | Reverse a payment (sets `reversed = true`, recalculates balances, writes `audit_logs`). |
| **Audit** | `GET /audit-logs` | Paginated change history (`?entity=`, `?limit=`, `?offset=`). |
| **Backup** | `GET /backup/export` | Export all tables as a JSON backup file (Owner only). |

## 5.2 Phases 2–4 Endpoints

| Area | Method & Endpoint | Purpose | Phase |
|---|---|---|---|
| **Ratings** | `GET /customers/{id}/rating` | Score (0–100), label, and repeat-loan eligibility. | 2 |
| **Ratings** | `POST /customers/{id}/rating/override` | Owner override with written reason. | 2 |
| **Reports** | `GET /reports/partner/{id}` | Partner statement PDF. | 2 |
| **Reports** | `GET /reports/monthly` | Monthly profit report (PDF or Excel). | 2 |
| **Assistant** | `POST /assistant/ask` | Natural-language question in, answer + deep-link references out. | 3 |
| **Access** | `POST /invites` | Invite a partner or staff member by email. | 4 |
