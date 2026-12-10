# Vault Architecture

This document describes the architecture implemented by the current Android app. The product documents in this folder also describe planned Firebase authentication, a FastAPI service, and PostgreSQL; those components are **not currently wired into the Gradle app**. Treat the source code as the source of truth for current runtime behavior.

## System overview

Vault is a single-module Android application (`:app`) built with Kotlin and Jetpack Compose. `MainActivity` is the composition root: it configures the secure window, owns the lock lifecycle, and selects the current screen. Screens call a singleton in-memory repository directly; there are no ViewModels, dependency injection framework, database, or API client in the current app.

```mermaid
flowchart TD
    OS[Android OS] --> ACT[MainActivity]
    ACT --> WINDOW[FLAG_SECURE and edge-to-edge setup]
    ACT --> LIFE[Activity lifecycle observer]
    ACT --> SECURITY[VaultSecurityStore]
    SECURITY --> PREFS[EncryptedSharedPreferences]
    ACT --> LOCK{Unlocked?}
    LOCK -- No --> LOCKSCREEN[AppLockScreen]
    LOCKSCREEN --> PIN[PIN setup or verification]
    LOCKSCREEN --> BIO[BiometricPrompt when enabled and available]
    PIN -->|valid| APP[VaultMainApp]
    BIO -->|success| APP
    LOCK -- Yes --> APP

    APP --> ROUTES[Tab selection and in-memory route stack]
    ROUTES --> SCREENS[Dashboard, partner, customer, loan, payment and More screens]
    SCREENS --> REPO[VaultRepository singleton]
    SCREENS --> DOMAIN[FinanceCalculator and MoneyFormatter]
    REPO --> FLOWS[StateFlow collections]
    FLOWS --> SCREENS
    REPO --> DOMAIN
```

### Main runtime responsibilities

| Area | Responsibility |
|---|---|
| `MainActivity.kt` | Sets `FLAG_SECURE`, enables edge-to-edge, creates the security store, observes app lifecycle, and switches between the lock screen and app. It also owns tab selection and the route stack. |
| `ui/screens/` | Renders screens, collects repository flows, performs screen-level interactions, and invokes callbacks supplied by `VaultMainApp`. |
| `ui/components/` | Shared Compose components, including the bottom tab bar, headers, cards, and phone dialer action. |
| `ui/theme/` | Compose colors, typography, and theme configuration. |
| `data/VaultModels.kt` | Partner, customer, loan, funding, installment, payment, summary, and audit-log models. |
| `data/VaultRepository.kt` | Seeded in-memory data, CRUD, validations, summaries, schedule/payment updates, and in-memory audit entries. |
| `domain/FinanceDomain.kt` | Money formatting and finance calculations, including loan schedules and partner share calculations. |
| `security/SecurityManager.kt` | PIN hashing, encrypted preferences, the local email whitelist helper, auto-lock policy, and biometric prompt integration. |

## Startup and local unlock

```mermaid
flowchart TD
    START[Activity created] --> SETUP[Create VaultSecurityStore and set secure window flag]
    SETUP --> LOCKED[isUnlocked starts false]
    LOCKED --> FIRST{PIN already configured?}
    FIRST -- No --> CREATE[Enter a 4-digit PIN twice]
    CREATE --> SAVE[Hash PIN with random salt and save in encrypted preferences]
    FIRST -- Yes --> CHECKBIO{Biometric enabled and device can authenticate?}
    CHECKBIO -- Yes --> PROMPT[Show Android BiometricPrompt]
    CHECKBIO -- No --> ENTER[Enter PIN]
    PROMPT -->|success| UNLOCK[Set isUnlocked true]
    PROMPT -->|cancel or error| ENTER
    ENTER --> VERIFY[Verify PIN hash]
    VERIFY -->|correct| UNLOCK
    VERIFY -->|incorrect| ENTER
    UNLOCK --> MAIN[Show VaultMainApp]
    MAIN --> STOP[Activity receives ON_STOP]
    STOP --> TIMER[Remember background timestamp]
    TIMER --> RESUME[Activity receives ON_START]
    RESUME --> TIMEOUT{Background for at least 5 minutes?}
    TIMEOUT -- Yes --> LOCKED
    TIMEOUT -- No --> MAIN
    MAIN --> MANUAL[User taps lock action]
    MANUAL --> LOCKED
```

`VaultSecurityStore` persists the PIN salt/hash and biometric preference in encrypted shared preferences. PIN hashes use PBKDF2-HMAC-SHA256 with a per-PIN random salt. The lock state and its background timestamp are held in Compose state by `MainActivity`; the lock is re-applied at startup because `isUnlocked` initially starts as `false`.

**Important authentication boundary:** the implemented gate is a local PIN/biometric app lock. The planning documents describe Google Sign-In, Firebase Authentication, and owner-email authorization, but the current app has no Google/Firebase sign-in screen or Firebase dependency. `OwnerWhitelist` and signed-in-email preference accessors exist as security utilities, but the active startup flow does not call them. Do not treat the current local lock as server-backed user authentication.

## Screen and navigation flow

`VaultMainApp` uses a selected-tab integer and a remembered list of `VaultRoute` values; it does not use Navigation Compose. Forward navigation pushes a typed route, and screen callbacks pop or push routes. The bottom bar appears only on `MainTabs`.

```mermaid
flowchart TD
    ROOT[MainTabs] --> DASH[Dashboard tab]
    ROOT --> PARTNERS[Partners tab]
    ROOT --> CUSTOMERS[Customers tab]
    ROOT --> MORE[More tab]

    DASH -->|open partner| PARTNER_PROFILE[Partner profile]
    DASH -->|new loan| NEW_LOAN[New loan]
    DASH -->|loans or due item| LOANS[Loans list or loan detail]
    DASH -->|view all dues| CALENDAR[Dues calendar]
    DASH -->|capital summary| PARTNERS

    PARTNERS --> PARTNER_PROFILE
    PARTNERS --> ADD_PARTNER[Add partner]
    PARTNER_PROFILE --> EDIT_PARTNER[Edit partner]
    PARTNER_PROFILE -->|add customer for partner| CUSTOMER_FORM[Add customer with partner preselected]
    PARTNER_PROFILE --> CUSTOMER_PROFILE[Customer profile]

    CUSTOMERS --> CUSTOMER_PROFILE
    CUSTOMERS --> CUSTOMER_FORM
    CUSTOMER_PROFILE --> EDIT_CUSTOMER[Edit customer]
    CUSTOMER_PROFILE -->|new loan| NEW_LOAN
    CUSTOMER_PROFILE --> LOANS
    CUSTOMER_PROFILE --> PAYMENT[Record payment]

    MORE --> LOANS
    MORE --> CALENDAR
    LOANS --> LOAN_DETAIL[Loan detail]
    LOAN_DETAIL --> CUSTOMER_PROFILE
    LOAN_DETAIL --> PAYMENT
    LOANS --> NEW_LOAN
    CALENDAR --> LOAN_DETAIL
    NEW_LOAN -->|add customer in context| CUSTOMER_FORM
```

The route stack records the actual parent screen, so Android system back and the app's back actions pop to the previous route. When the stack is at the tab root, system back from Partners, Customers, or More selects Dashboard; system back from Dashboard follows normal Android activity behavior.

### Main screen connections

- **Dashboard:** opens partner profiles, new loans, loan details, the loan list, and the dues calendar.
- **Partners:** opens a partner profile or partner form. A profile can open/edit a customer or partner and can create a customer associated with that partner.
- **Customers:** opens a customer profile or form. A profile can edit the customer, create a loan for them, open a loan, or record a payment.
- **More:** exposes the loan list and dues calendar, along with theme, lock, and backup-related actions.
- **Loans and dues:** loan list and calendar open a loan detail; loan detail opens its customer or a payment form.
- **Forms:** create/edit screens call the repository and then invoke `onSaved` to pop to their parent. A new-loan flow can open a customer form and return to the loan screen.

## Data and calculation flow

```mermaid
sequenceDiagram
    actor User
    participant Screen as Compose screen
    participant App as VaultMainApp
    participant Repo as VaultRepository
    participant Domain as FinanceCalculator
    participant Flow as StateFlow

    User->>Screen: Select action or submit form
    Screen->>Repo: Call repository operation
    Repo->>Repo: Validate inputs and business constraints
    opt Loan creation or schedule update
        Repo->>Domain: Generate repayment schedule
        Domain-->>Repo: Scheduled installments
    end
    Repo->>Repo: Update in-memory models and audit entries
    Repo-->>Flow: Publish updated StateFlow values
    Flow-->>Screen: collectAsState receives new values
    Screen-->>User: Recompose with updated data
    opt Navigation requested
        Screen->>App: Invoke navigation callback
        App->>App: Push or pop a VaultRoute
    end
```

`VaultRepository` owns `MutableStateFlow`s for partners, partner transactions, customers, loans, installments, payments, and audit entries. Screens observe the public read-only `StateFlow`s with `collectAsState()` and call repository methods for mutations. Summary values are calculated from those current collections; the dashboard combines these summaries with domain formatting and partner-share chart calculations.

The core record relationships are:

```mermaid
erDiagram
    PARTNER ||--o{ PARTNER_TRANSACTION : has
    PARTNER ||--o{ CUSTOMER : associated_with
    CUSTOMER ||--o{ LOAN : borrows
    LOAN ||--|{ LOAN_FUNDING : funded_by
    PARTNER ||--o{ LOAN_FUNDING : contributes_to
    LOAN ||--o{ INSTALLMENT : scheduled_as
    INSTALLMENT ||--o{ PAYMENT : receives
```

Loan creation validates the customer, funding partners, positive amounts, and available partner balances. It stores a loan and uses `FinanceCalculator.generateSchedule()` to create installments. Recording a payment validates it against the installment's remaining balance, adds a payment record, updates the installment's paid amount/status, and creates an audit entry. Reversals mark a payment as reversed and adjust the installment rather than deleting the payment.

All monetary fields are integer paise (`Long`); `MoneyFormatter` converts to rupee display strings. `FinanceCalculator.allocatePayment()` contains the documented overdue-interest/current-interest/principal allocation helper, but the current payment repository path stores an aggregate amount paid per installment rather than persisting a component-by-component allocation.

## Persistence and current boundaries

- Business records and audit entries are seeded and held in process memory by `VaultRepository`; they are not saved to a database and are lost when the process restarts.
- PIN-related settings use encrypted shared preferences. This is separate from business-data storage.
- The current repository does not call a backend. The FastAPI, PostgreSQL, Firebase, storage, and notification material in the product docs represents planned architecture, not a running integration.
- `exportBackupJson()` currently returns a small JSON summary of record counts, not a serialized backup of all business records.
- `OwnerWhitelist` and the signed-in email preference helpers are not connected to the active app-start flow.

## Code and product references

- App routing and lock lifecycle: `app/src/main/java/com/example/vault/MainActivity.kt`
- Local security: `app/src/main/java/com/example/vault/security/SecurityManager.kt`
- Models and in-memory data: `app/src/main/java/com/example/vault/data/`
- Financial rules in executable code: `app/src/main/java/com/example/vault/domain/FinanceDomain.kt`
- Implemented screens: `app/src/main/java/com/example/vault/ui/screens/`
- Intended product navigation: `06-UI-UX-and-Screen-Map.md`
- Intended authentication and API architecture: `02-SRS.md` and `05-API-Specification.md`
