# ADR-003: Realistic Simulated Payment Gateway Architecture

- **Status:** Accepted
- **Date:** 2026-12-09
- **Deciders:** Solution Architect, Backend Lead

---

## 1. Context

An e-commerce MVP must demonstrate a realistic checkout and payment experience across multiple Indian/global payment rails (**Credit/Debit Card**, **UPI**, **NetBanking**, **Cash on Delivery (COD)**), including 3DS/OTP confirmation and failure handling (declined card, insufficient funds, timeout), without integrating live merchant accounts (Razorpay/Stripe) or handling real PCI-DSS cardholder data.

## 2. Decision

We will build an internal **`SimulatedPaymentService`** behind a clean `PaymentGatewayPort` interface, supporting:

1. **Supported Payment Methods (`PaymentMethod` enum):**
   - `CARD` (stores only masked last-4 digits and card network, never full PAN or CVV)
   - `UPI` (validates UPI ID format `name@handle`)
   - `NET_BANKING` (bank code selection)
   - `COD` (Cash on Delivery — bypasses OTP, marks payment `SUCCEEDED` and confirms order)
2. **Two-Phase Payment State Machine:**
   - **Phase 1 (`POST /api/v1/payments/initiate`):** Accepts `PaymentInitiateForm` (`orderId`, `paymentMethod`, `idempotencyKey`, validated method-specific masked details). Validates order ownership and `PAYMENT_PENDING` or `PLACED` state. Creates `PaymentTransaction` in `OTP_REQUIRED` (for Card/UPI/Net Banking) or immediately succeeds for COD.
   - **Phase 2 (`POST /api/v1/payments/confirm`):** Accepts `PaymentVerifyForm` (`transactionId`, `otpCode`, optional `simulatedOutcome`: `SUCCESS` or `FAILED`).
3. **Deterministic Simulation Rules (Dev/Test):**
   - Valid issued OTP + `simulatedOutcome = SUCCESS` -> transitions payment to `SUCCEEDED`, transitions order to `PAID`, deducts stock, and creates an invoice.
   - `simulatedOutcome = FAILED` -> transitions payment to `FAILED`; the order remains `PAYMENT_PENDING` so the customer can retry.
4. **Idempotency:** Duplicate `initiate` requests with the same `idempotencyKey` return the existing `PaymentDto` instead of creating duplicate transactions.
5. **Retry after decline:** A failed transaction is terminal and cannot be verified again. The customer retries against the existing `PAYMENT_PENDING` order by initiating a new payment transaction with a fresh idempotency key; the backend reacquires/extends the inventory hold. The UI replaces the failed attempt and only then presents the new OTP challenge.
6. **Environment boundary:** Demo OTP hints and instant success/failure controls are available only in development/demo builds. Production builds hide these simulator-only UI controls; the production OTP is delivered through the configured outbox channel.

## 3. Alternatives Considered

| Option | Pros | Cons | Verdict |
| :--- | :--- | :--- | :--- |
| **Stripe / Razorpay Sandbox** | Real external webhook flow | Requires external API keys, internet access, and secret setup | Rejected for zero-setup MVP |
| **Instant Auto-Approve Button** | Minimal code | Unrealistic UX, cannot test failure/retry paths | Rejected |
| **Two-Phase Simulated Gateway (Chosen)** | Zero external keys, realistic OTP + failure simulation, clean `PaymentGatewayPort` abstraction | Requires strict non-storage of raw PAN/CVV | **Accepted** |

## 4. Consequences

- **Positive:** Future integration with Stripe or Razorpay only requires a new `PaymentGatewayPort` implementation.
- **Positive:** QA triad tests can deterministically exercise success, decline, insufficient funds, timeout, and idempotency scenarios.
