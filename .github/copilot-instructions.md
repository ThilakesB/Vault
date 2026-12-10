# Copilot instructions for Vault

## Project shape

- This repository contains a single Android app module (`:app`), written in Kotlin with Jetpack Compose. The product documentation in `docs/` describes future/backend scope; the current Gradle project builds the Android app only.
- `MainActivity.kt` owns app-lock lifecycle handling and the app's route stack. `VaultMainApp` maps routes and bottom-navigation tabs to screens. Preserve the route hierarchy when adding screens: push routes for forward navigation, pop for in-app/system back, and return to Dashboard when backing out of a selected non-dashboard tab.
- UI is organized under `ui/screens`, reusable Compose elements under `ui/components`, and styling under `ui/theme`. Screens receive callbacks from `VaultMainApp` rather than navigating independently.
- `VaultRepository` is currently a singleton, seeded in-memory repository exposing `StateFlow` data and CRUD operations. `FinanceCalculator` contains the domain calculations; `VaultModels.kt` contains shared data models. Do not imply repository data is persisted across process restarts.
- `security/SecurityManager.kt` contains PIN hashing, whitelist and auto-lock policy, encrypted preference storage, and biometric helpers. `MainActivity` applies the secure-window flag and relocks the app after the configured background timeout.

## Domain conventions

- Store money as integer paise (`Long`); convert and format through `MoneyFormatter`. Never store monetary amounts as floating-point values.
- Keep loan scheduling, interest calculations, and money formatting in `FinanceCalculator`/`MoneyFormatter`; `VaultRepository` computes current summaries and enforces mutation constraints. `FinanceCalculator.allocatePayment()` defines overdue-interest, current-interest, then principal priority, but the current payment flow tracks aggregate installment payments.
- Repository operations return `Result` where failures need to be surfaced; preserve audit logging and payment-reversal semantics in mutations.
- Follow the existing Compose flow: screens observe repository `StateFlow`s and receive explicit callbacks for navigation and actions.

## Build, test, and lint

Run these from the repository root with the Windows Gradle wrapper:

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat testDebugUnitTest --tests "com.example.vault.FinanceCalculationsTest"
.\gradlew.bat testDebugUnitTest --tests "com.example.vault.FinanceCalculationsTest.indian rupee formatting groups digits correctly"
.\gradlew.bat lintDebug
```

The focused test filter accepts a test class or the fully qualified class-and-test display name. Instrumentation tests require a connected Android device or emulator:

```powershell
.\gradlew.bat connectedDebugAndroidTest
```

Unit tests are under `app/src/test`; device tests are under `app/src/androidTest`. There is no separate configured formatter or linter task beyond Android lint in the current Gradle setup.

## Product references

- `docs/Architecture.md` describes the implemented app startup, local unlock, navigation, and data flow; distinguish it from planned integrations in the product specs.
- `docs/06-UI-UX-and-Screen-Map.md` describes the four primary tabs and screen hierarchy.
- `docs/03-Business-Rules-and-Formulas.md` is the reference for financial rules and calculations.
- `docs/07-Security-Compliance-and-Test-Plan.md` documents security expectations and product-level acceptance cases.
