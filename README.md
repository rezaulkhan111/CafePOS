# CafePOS — Offline-First Android Café Point of Sale App

CafePOS is an offline-first Android Café Point-of-Sale application built with Kotlin, Jetpack Compose, MVVM architecture, Room Database, and WorkManager.

---

## Architecture & Project Structure

* **Package:** `machine.code.offliecafepos`
* **UI Layer (Compose + MVVM):**
  * `CafePosAppView`: Root Composable coordinator managing navigation between Catalog, Customization, Draft Order, Checkout, and Sales Summary screens.
  * `CatalogVM`: ViewModel handling product listing, size/modifier rule validation (`validate()`), and draft order price computation.
  * `CheckoutVM`: Payment state machine supporting Cash, Card, and Split tender modes with transactional Room state updates.
* **Pricing & Validation Engine (`feature/order`, `feature/CatalogVM`):**
  * Pure Kotlin functions (`validate()` and `priceOrder()`) operating on long poisha values (`1 BDT = 100 poisha`).
  * Implements P1 (bakery 3-for-2 discount), P2 (happy hour 10% discount between 15:00 and 17:00 Asia/Dhaka), T1 vs DEVS10 coupon selection, and 5% VAT.
* **Payment Gateway (`payment`, `repository`):**
  * `CardTerminalGateway`: Suspend wrapper around `LegacyCardTerminal.java` with 15-second timeout and query status recovery.
  * `CardPaymentRepository`: Handles claim-for-dispatch transaction locking and payment attempt state transitions (`PREPARED` → `DISPATCHED` → `APPROVED`/`DECLINED`/`UNKNOWN`).
* **Persistence & Synchronization (`data`, `data/sync`):**
  * Room database (`CafePosDatabase`) with entities: `OrderEntity`, `OrderLineEntity`, `PaymentEntity`, `CardAttemptEntity`, and `ReceiptCounterEntity`.
  * `OrderSyncWorker`: WorkManager background job with exponential backoff for FIFO order uploads.
  * `ServerClock`: Resilient server-time provider using `SystemClock.elapsedRealtime()` anchored timestamps to prevent device clock tampering.
  * `FakeServerApi`: In-app simulated server supporting network latency (300–2000 ms), 20% IOException, 10% HTTP 500 error after save, duplicate retry detection, and Catalog V2 toggle.

---

## Test Suite & Commands

Run all unit tests on JVM using Gradle:

```bash
./gradlew test
```

### Key Unit Test Classes:
1. **Catalog Validation (`CatalogValidationTest`):** Covers TC-01 to TC-04 (size requirements, modifier group limits, R1/R2 dependency rules, combined violations, and replacement catalog decoupling).
2. **Pricing Engine (`OrderPricingTest`):** Covers TC-05 to TC-09 (line totals, TC-06 full scenario breakdown, exact happy-hour boundaries 15:00–17:00 Asia/Dhaka, T1 vs coupon comparison, coupon expiry, half-poisha rounding, and clock independence).
3. **Card Terminal & Payments (`CardPaymentAndRecoveryTest`):** Covers TC-10 to TC-13 and TC-17 (Cash change, card decline 1013, duplicate callback 1055, split tender, missing callback 1077, and SDK NOT_FOUND process recovery).
4. **Offline Sync (`OfflineSyncTest`):** Covers TC-14 to TC-16 (FIFO upload, duplicate retry after lost response, 5-failure threshold, and manual retry).
5. **Sales Summary Seeding (`AppendixBSeederTest`):** Covers TC-18 (idempotent seeding of Appendix B sample orders O1–O6 yielding 6 orders, BDT 4,914 payable, BDT 2,325 cash, BDT 2,589 card, and Croissant 9 units).

---

## Building the Debug APK

To assemble the debug APK:

```bash
./gradlew :app:assembleDebug
```

Verified output location:
`app/build/outputs/apk/debug/app-debug.apk`
