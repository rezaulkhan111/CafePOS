# CafePOS Assessment Answers (Q1–Q6)

### Q1: TC-06 Full Pricing Scenario Breakdown
* **Expected vs. Observed:**
  * **P1 (Bakery 3-for-2 Discount):** 1 free Brownie @ 12,000 poisha = **BDT 120.00**
  * **P2 (Happy Hour 10% Discount):** 10% of 82,000 poisha (Latte Large Oat line) = **BDT 82.00**
  * **Subtotal:** 136,000 - 12,000 - 8,200 = **BDT 1,158.00** (115,800 poisha)
  * **Selected Order Discount:** Coupon `DEVS10` (10% of 115,800) = **BDT 115.80** (11,580 poisha) (beats T1 threshold discount of BDT 80.00)
  * **VAT (5%):** 5% of 104,220 = **BDT 52.11** (5,211 poisha)
  * **Final Payable:** 104,220 + 5,211 = 109,431 poisha → Rounded half-up to whole BDT = **BDT 1,094** (109,400 poisha)
* **Runnable Command:**
  `./gradlew test --tests machine.code.offliecafepos.feature.order.OrderPricingTest.tc06_fullPricingScenario_nov20_1530_withDEVS10`

---

### Q2: Poisha Arithmetic & Half-Up Rounding Strategy
* **Intermediate Step Percentage Calculations:**
  Each percentage step (P2 Happy Hour, DEVS10 coupon discount, 5% VAT) is calculated using exact poisha arithmetic and rounded half-up to the nearest single poisha:
  `BigDecimal.valueOf(poisha).multiply(BigDecimal.valueOf(rate)).movePointLeft(2).setScale(0, RoundingMode.HALF_UP).longValueExact()`
* **Final Payable Rounding:**
  Only the final payable (discounted subtotal + VAT) is rounded half-up to the nearest whole BDT (100 poisha):
  `BigDecimal.valueOf(discountedSubtotal + vat, 2).setScale(0, RoundingMode.HALF_UP).movePointRight(2).longValueExact()`
* **Runnable Command:**
  `./gradlew test --tests machine.code.offliecafepos.feature.order.OrderPricingTest.tc09_halfPoishaRoundingAndClockIndependence`

---

### Q3: SDK Status Recovery & `NOT_FOUND` Reconciliation
* **Observed Behavior:**
  If an in-flight card attempt callback is missing or interrupted by process restart, the app queries `queryStatus(ref)`. Because the simulated Java SDK stores terminal status in memory (`ConcurrentHashMap`), a fresh SDK instance following process restart returns `"NOT_FOUND"`.
* **App Recovery Handling:**
  `CardTerminalGateway` converts `"NOT_FOUND"` to `CardResult.Unknown`. `CheckoutVM` catches this, preserves the saved `CardAttemptEntity` in Room, and updates the checkout stage to `NEEDS_RECONCILIATION`. The cashier is prompted to verify payment status before taking further action, preventing duplicate charges.
* **SDK Limitation Note:**
  `NOT_FOUND` from an in-memory terminal SDK cannot be treated as proof that no charge occurred on the terminal hardware.
* **Runnable Command:**
  `./gradlew test --tests machine.code.offliecafepos.payment.CardPaymentAndRecoveryTest.tc17_sdkNotFoundAfterProcessDeath_preservesAttemptForReconciliation`

---

### Q4: 20 November 2026 Sales Summary Metrics (Appendix B Seeded Orders O1–O6)
* **Observed Metrics:**
  * **Total Orders:** 6
  * **Total Payable:** **BDT 4,914.00** (491,400 poisha)
  * **Cash Total:** **BDT 2,325.00** (232,500 poisha)
  * **Card Total:** **BDT 2,589.00** (258,900 poisha)
  * **Top Item Sold:** **Croissant** with **9 units** (O1: 1 unit, O4: 2 units, O6: 6 units)
* **Runnable Command:**
  `./gradlew test --tests machine.code.offliecafepos.data.seed.AppendixBSeederTest.verifyAppendixBOrderPricing`

---

### Q5: Offline Order Duplicate Retry & Server Acceptance Recovery
* **Observed Behavior:**
  When `OrderSyncWorker` posts an order to `FakeServerApi`, if the server processes and saves the order but a network failure occurs before the client receives the HTTP response, the local sync status remains `PENDING`. Upon reconnect or retry, the client resends the upload request with the original `clientOrderId`. `FakeServerApi` looks up the existing server-side record, detects the duplicate `clientOrderId`, and responds with `duplicate = true` and the original `serverOrderNo`.
* **Runnable Command:**
  `./gradlew test --tests machine.code.offliecafepos.data.sync.OfflineSyncTest.tc15_lostResponseAndDuplicateRetry`

---

### Q6: Five-Failure Threshold & Manual Retry
* **Observed Behavior:**
  Each failed upload increment `syncAttempts`. On the 5th failure (`syncAttempts >= 5`), `OrderSyncDao` sets `syncStatus = 'FAILED'`. The order remains persisted in Room and is displayed in `FailedOrdersView` with a "Retry" button. Tapping "Retry" invokes `resetForRetry()`, which resets `syncStatus = 'PENDING'` and `syncAttempts = 0`, then re-enqueues WorkManager to retry uploading the original payload without repricing.
* **Runnable Command:**
  `./gradlew test --tests machine.code.offliecafepos.data.sync.OfflineSyncTest.tc16_fiveFailureLimitAndManualRetry`
