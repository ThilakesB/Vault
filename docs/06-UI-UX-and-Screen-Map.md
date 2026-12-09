# 6. UI/UX Specification & Stitch Screen Map

## 6.1 Navigation & Design Rules
- **Bottom Navigation Bar (4 Tabs):** `Dashboard`, `Partners`, `Customers`, `More` (Loans, Reports, Assistant, Settings).
- **2-Tap Rule:** Any key figure is reachable within at most 2 taps from the Dashboard.
- **Typography & Numbers:** Minimum text size `16sp`, high contrast, large bold numbers with labels beneath, Indian grouping (`₹1,00,000`). Max 4 figures per card row.
- **Semantic Colours:**
  - **Green:** Money received, good status (`Excellent` / `Good`)
  - **Red:** Overdue, `Risky`
  - **Amber:** Due soon, `Average`
  - **Grey:** Completed / closed
- **Themes:** Light and Dark themes + large-text option.
- **Safety:** Empty states explain the next step (e.g., *"Add your first partner"*). Destructive actions require confirmation and state what will be recorded in the audit log.

## 6.2 Stitch Design System Mapping
The uploaded `stitch_unified_creative_design_system.zip` contains 40 HTML/CSS prototypes mapped to Jetpack Compose screens:

| Stitch Folder | Screen Name | Phase |
|---|---|---|
| `01_splash_p1` | Splash Screen | 1 |
| `02_sign_in_p1` | Google Sign-In | 1 |
| `03_access_denied_p1` | Access Denied (Non-whitelisted) | 1 |
| `04_app_lock_p1` | Biometric / PIN App Lock | 1 |
| `05_first_run_setup_p1` | First-Run Setup | 1 |
| `owner_dashboard` / `dark_owner_dashboard` | Owner Dashboard (Light & Dark) | 1 |
| `06_partner_list_p1` | Partner List (Search & Sort) | 1 |
| `07_partner_profile_p1` / `dark_partner_profile` | Partner Profile Overview | 1 |
| `08_partner_profile_customers_p1` | Partner Profile — Customers Tab | 1 |
| `09_partner_profile_transactions_p1` | Partner Profile — Transactions Tab | 1 |
| `10_partner_profile_earnings_p1` | Partner Profile — Earnings Tab | 1 |
| `11_add_edit_partner_p1` | Add / Edit Partner | 1 |
| `12_contribution_withdrawal_p1` | Record Contribution / Withdrawal | 1 |
| `13_customer_list_p1` | Customer List | 1 |
| `14_customer_profile_p1` / `dark_customer_profile` | Customer Profile | 1 |
| `16_add_edit_customer_p1` | Add / Edit Customer | 1 |
| `17_loans_list_p1` | Loans List | 1 |
| `18_loan_detail_p1` | Loan Detail & Schedule | 1 |
| `19_new_loan_p1` | New Loan (Step Form + Schedule Review) | 1 |
| `20_record_payment_p1` | Record Payment | 1 |
| `21_payment_success_p1` | Payment Success | 1 |
| `22_dues_calendar_p1` | Dues Calendar | 1 |
| `23_loan_closure_p1` | Loan Closure Summary | 1 |
| `28_notifications_p1` | Notifications | 1/2 |
| `29_settings_home_p1` | Settings Home | 1 |
| `30_security_settings_p1` | Security Settings (PIN / Biometric) | 1 |
| `33_backup_export_p1` | Backup & Export | 1 |
| `34_audit_log_p1` | Audit Log Viewer | 1 |
| `15_customer_rating_detail_p2` | Customer Rating Detail | 2 |
| `24_reports_hub_p2` | Reports Hub | 2 |
| `25_profit_sharing_p2` | Profit Sharing Calculator | 2 |
| `26_analytics_p2` | Analytics | 2 |
| `31_rating_rules_p2` | Rating Rules Settings | 2 |
| `27_ai_assistant_p3` | AI Assistant Chat | 3 |
| `32_users_access_p4` | Users & Access Management | 4 |
| `vault_component_sheet_states` | Shared Component Library & States | All |
| `vault_clickable_prototype` | Interactive Clickable Prototype | Reference |
