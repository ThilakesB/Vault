# 8. Roadmap, Sprint Plan & Open Questions

## 8.1 Sprint Plan (Part-Time Solo Developer)

| Phase | Goal | Main Work | Estimate |
|---|---|---|---|
| **0** | Preparation | Confirm open questions, set up repo, Firebase project, PostgreSQL, review Stitch mockups | 1 week |
| **1a** | Foundation | Google Sign-In, whitelist, app lock, DB schema + migrations, partner CRUD | 2 weeks |
| **1b** | Lending Core | Customers, loans with schedule generation, payments, balance rules | 2 weeks |
| **1c** | Visibility | Dashboard, partner profile, customer profile, audit log, backup export | 2 weeks |
| **1d** | Pilot | Owner enters real data, bug fixes, release to owner's phone | 1 week |
| **2** | Rating, Reminders, Reports | Rating engine, FCM push alerts, WhatsApp reminder, PDF & Excel reports | 3 weeks |
| **3** | AI Assistant | Read-only data tools, chat screen, summaries, Tamil support | 3 weeks |
| **4** | Roles | Partner & staff roles, invites, partner profile view, server-side filtering | 3 weeks |

> **Gate between phases:** The owner signs off the previous phase after using it on real data.

## 8.2 Key Risks & Mitigations
- **Legal/licensing gap:** Consult a lawyer/CA before launch.
- **Calculation disputes:** Store integer paise, write unit tests, reconcile against paper ledger.
- **Data loss/leak:** Encrypted storage, daily backups, strict server-side access control.
- **Scope creep:** Keep Phase 1 strictly to MVP requirements; defer extras to Phases 2–4.

## 8.3 Open Questions for the Owner
1. Is the interest rate monthly or yearly, and is it fixed per loan or set per customer?
2. Does one loan come from one partner, or can several partners fund one loan?
3. Is profit shared by funded amount, by share of the pool, or equally?
4. Can partners withdraw money, and with what notice?
5. Do customers pay in cash, UPI, or both, and who collects the payment?
6. Should customers have a guarantor on record?
7. Is Tamil needed in Phase 1 screens or only later?
