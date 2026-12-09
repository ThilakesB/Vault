# 1. Business Requirements Document (BRD)

## 1.1 Vision and Scope
**Vault (Partner Finance Manager)** gives the business owner one clear screen for a private lending business where ~40 partners pool money and the business lends it to customers. In Phase 1, only the owner logs in and sees every partner, customer, loan, and payment.

- **In Scope (Phase 1 MVP):** Google Sign-In (whitelisted owner), biometric/PIN app lock, owner dashboard, partner list & profile, customer list & profile, loan creation with schedule generation, payment recording & reversal, basic interest tracking, audit log, and backup export.
- **Out of Scope (Phase 1):** Partner logins, customer logins, automatic bank/UPI collection, AI assistant, and automated customer rating engine (added in Phases 2–4).

## 1.2 Background
The owner runs a private lending business with ~40 partners. Each partner contributes a lump sum (typically ₹1,00,000 to ₹2,00,000). The pooled money is lent to customers, who pay interest. Tracking who holds what, who lent to whom, and who pays on time on paper/memory makes decisions on repeat loans and profit sharing slow and error-prone.

## 1.3 Business Objectives

| ID | Objective | Success Measure |
|---|---|---|
| **BO-1** | See total holding, lent amount, and available funds instantly | Dashboard loads in under 3 seconds with exact totals |
| **BO-2** | Know each partner's holding, share, and customers at a glance | Any partner profile reachable in 2 taps |
| **BO-3** | Track every customer's loans and payment behaviour | 100% of loans have a complete payment history |
| **BO-4** | Decide on repeat loans using a fair rating | Every completed customer has a rating (Phase 2) |
| **BO-5** | Know interest earned, expected, and overdue | Reports match manual ledger records |
| **BO-6** | Replace paper and memory with one trusted record | All active loans entered within the first month |

## 1.4 Stakeholders

| Stakeholder | Role | Interest |
|---|---|---|
| **Owner (Father)** | Primary user, main partner | Full visibility and control |
| **Partners (~40)** | Investors | Know their share, balance, earnings (from Phase 4) |
| **Customers (~10 per partner)** | Borrowers | Fair, clear records (no app access) |
| **Developer (Thilak)** | Builder and maintainer | Clear scope, maintainable system |
| **Accountant / CA** | Compliance advisor | Accurate, exportable records |

## 1.5 Business Requirements

| ID | Requirement | Priority |
|---|---|---|
| **BR-01** | The owner must sign in securely and no one else can open the data | Must |
| **BR-02** | Keep a profile for each partner with contribution, share %, and balance | Must |
| **BR-03** | Show how much each partner has lent, available balance, and customer count | Must |
| **BR-04** | Keep a profile for each customer with full loan and payment history | Must |
| **BR-05** | Show total holding, total lent, and interest earned, expected, and overdue on one dashboard | Must |
| **BR-06** | Record each loan's amount, rate, tenure, and funding partner(s) | Must |
| **BR-07** | Record payments and flag late or missed ones | Must |
| **BR-08** | Rate customers from payment behaviour to guide repeat lending (Phase 2) | Should |
| **BR-09** | Remind the owner of dues and overdue loans (Phase 2) | Should |
| **BR-10** | Export reports for partners and for the accountant (Phase 2) | Should |
| **BR-11** | Offer an AI assistant that answers questions about the data (Phase 3) | Could |
| **BR-12** | Allow partners to see only their own profile (Phase 4) | Later |

## 1.6 Assumptions & Constraints
- **Currency:** Indian Rupees (₹), displayed in Indian digit-grouping style (`1,00,000`).
- **Loan Funding:** Funded by one partner (default) or split across multiple partners.
- **Interest:** Simple interest at a fixed monthly or yearly rate per loan.
- **Profit Sharing:** Proportional to the money each partner has lent out.
- **Data Entry:** Manual in Phase 1 (no bank/UPI integration).
- **Resources & Hosting:** One part-time developer; low-cost hosting (Firebase free tier + small VPS/managed container).
- **Usability:** Non-technical primary user; large readable numbers, simple navigation.

## 1.7 Success Criteria
1. Owner uses the app daily for two weeks without reverting to paper.
2. Dashboard totals match the owner's manual ledger within ₹1.
3. Any partner's profile is found and understood within 10 seconds.

## 1.8 Glossary
- **Partner:** One of the ~40 investors who contribute to the pool.
- **Holding:** Total money a partner has put into the pool (Contributions − Withdrawals).
- **Share %:** Partner holding divided by total pool.
- **Available Balance:** Holding not currently lent out.
- **Customer:** A borrower who takes a loan.
- **Principal:** The original loan amount.
- **Overdue:** A payment past its due date and not yet paid.
