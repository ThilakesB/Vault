# 4. Data Model (PostgreSQL Schema)

All monetary columns use `BIGINT` in **paise** (`1 INR = 100 paise`).

## 4.1 Entity-Relationship Summary
- `users` (1) $\leftrightarrow$ (0..1) `partners`
- `partners` (1) $\rightarrow$ (N) `partner_transactions`
- `partners` (1) $\rightarrow$ (N) `loan_funding`
- `customers` (1) $\rightarrow$ (N) `loans`
- `customers` (1) $\rightarrow$ (N) `ratings`
- `loans` (1) $\rightarrow$ (N) `loan_funding`
- `loans` (1) $\rightarrow$ (N) `installments`
- `installments` (1) $\rightarrow$ (N) `payments`

## 4.2 PostgreSQL DDL

```sql
-- 1. Users (Auth & Roles)
CREATE TABLE users (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email           TEXT NOT NULL UNIQUE,
    name            TEXT NOT NULL,
    role            TEXT NOT NULL CHECK (role IN ('owner', 'partner', 'staff')),
    active          BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 2. Partners (~40 investors)
CREATE TABLE partners (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID REFERENCES users(id) ON DELETE SET NULL,
    name            TEXT NOT NULL,
    phone           TEXT NOT NULL,
    photo_url       TEXT,
    address         TEXT,
    joined_on       DATE NOT NULL,
    status          TEXT NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'inactive')),
    notes           TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 3. Partner Transactions (Contributions & Withdrawals)
CREATE TABLE partner_transactions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    partner_id      UUID NOT NULL REFERENCES partners(id) ON DELETE RESTRICT,
    type            TEXT NOT NULL CHECK (type IN ('contribution', 'withdrawal')),
    amount_paise    BIGINT NOT NULL CHECK (amount_paise > 0),
    date            DATE NOT NULL,
    note            TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 4. Customers (Borrowers - archived, never hard-deleted)
CREATE TABLE customers (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name            TEXT NOT NULL,
    phone           TEXT NOT NULL,
    address         TEXT,
    photo_url       TEXT,
    id_proof_url    TEXT,
    guarantor_name  TEXT,
    guarantor_phone TEXT,
    status          TEXT NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'archived')),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 5. Loans
CREATE TABLE loans (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id             UUID NOT NULL REFERENCES customers(id) ON DELETE RESTRICT,
    principal_paise         BIGINT NOT NULL CHECK (principal_paise > 0),
    rate_percent_monthly    NUMERIC(5, 2) NOT NULL CHECK (rate_percent_monthly >= 0),
    tenure_months           INTEGER NOT NULL CHECK (tenure_months > 0),
    repayment_type          TEXT NOT NULL CHECK (repayment_type IN ('monthly_interest_principal_end', 'emi')),
    start_date              DATE NOT NULL,
    status                  TEXT NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'closed', 'defaulted')),
    closing_summary         JSONB,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 6. Loan Funding (One row per funding partner; sum = principal_paise)
CREATE TABLE loan_funding (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    loan_id         UUID NOT NULL REFERENCES loans(id) ON DELETE CASCADE,
    partner_id      UUID NOT NULL REFERENCES partners(id) ON DELETE RESTRICT,
    amount_paise    BIGINT NOT NULL CHECK (amount_paise > 0),
    UNIQUE (loan_id, partner_id)
);

-- 7. Installments (Generated on loan creation)
CREATE TABLE installments (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    loan_id             UUID NOT NULL REFERENCES loans(id) ON DELETE CASCADE,
    installment_no      INTEGER NOT NULL,
    due_date            DATE NOT NULL,
    principal_due_paise BIGINT NOT NULL DEFAULT 0 CHECK (principal_due_paise >= 0),
    interest_due_paise  BIGINT NOT NULL DEFAULT 0 CHECK (interest_due_paise >= 0),
    status              TEXT NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'partial', 'paid', 'overdue'))
);

-- 8. Payments (Reversal keeps original row)
CREATE TABLE payments (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    installment_id  UUID NOT NULL REFERENCES installments(id) ON DELETE RESTRICT,
    paid_on         DATE NOT NULL,
    amount_paise    BIGINT NOT NULL CHECK (amount_paise > 0),
    mode            TEXT NOT NULL CHECK (mode IN ('cash', 'upi', 'bank')),
    note            TEXT,
    reversed        BOOLEAN NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 9. Ratings (Phase 2 - new row per recalculation)
CREATE TABLE ratings (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id     UUID NOT NULL REFERENCES customers(id) ON DELETE CASCADE,
    score           INTEGER NOT NULL CHECK (score BETWEEN 0 AND 100),
    label           TEXT NOT NULL CHECK (label IN ('Excellent', 'Good', 'Average', 'Risky')),
    computed_on     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    override_label  TEXT CHECK (override_label IN ('Excellent', 'Good', 'Average', 'Risky')),
    override_reason TEXT
);

-- 10. Audit Logs (Write-only)
CREATE TABLE audit_logs (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL REFERENCES users(id),
    entity          TEXT NOT NULL,
    entity_id       UUID NOT NULL,
    action          TEXT NOT NULL CHECK (action IN ('create', 'update', 'delete', 'reverse', 'override')),
    old_value       JSONB,
    new_value       JSONB,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 11. Settings (Key-value config: rating weights, grace days, whitelist)
CREATE TABLE settings (
    key             TEXT PRIMARY KEY,
    value           JSONB NOT NULL,
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Performance Indexes
CREATE INDEX idx_partner_tx_partner ON partner_transactions(partner_id);
CREATE INDEX idx_loans_customer ON loans(customer_id);
CREATE INDEX idx_loans_status ON loans(status);
CREATE INDEX idx_loan_funding_partner ON loan_funding(partner_id);
CREATE INDEX idx_installments_loan ON installments(loan_id);
CREATE INDEX idx_installments_due_status ON installments(due_date, status);
CREATE INDEX idx_payments_installment ON payments(installment_id);
CREATE INDEX idx_audit_logs_entity ON audit_logs(entity, entity_id);
```
