# Local Dev & Production Deployment Runbook â€” Amazon MVP

> **Version:** 1.0.0 | **Last Updated:** 2026-12-10
> **Stack:** Java 25 + Spring Boot 4.1.3 + Springdoc 3.2.1 + Flyway 13.13.0 + H2 / PostgreSQL 16+ | Angular 20.3 + Node.js

---

## 1. Prerequisites

| Tool | Minimum Version | Verification Command |
| :--- | :--- | :--- |
| **Java JDK** | 25 | `java -version` |
| **Apache Maven** | 3.9+ | `mvn -version` |
| **Node.js & npm** | 20+ / 10+ | `node -v ; npm -v` |
| **Angular CLI** | 20.3.x | `.\node_modules\.bin\ng.cmd version` (Windows) |
| **PostgreSQL** *(Prod only)* | 16+ | `psql --version` |

---

## 2. Local Development Setup (Zero-Setup H2 Profile)

The `dev` profile (`application-dev.yml`) uses **H2 in PostgreSQL compatibility mode** (`jdbc:h2:file:./data/amazon_mvp_dev;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;AUTO_SERVER=TRUE`) and automatically executes Flyway migrations. Profiles must be selected explicitly; production requires `prod` and a `JWT_SECRET` environment variable.

### 2.1 Start the Backend (Port `8080`)
```powershell
cd C:\Users\techd\Documents\workspace-spring-tool-suite-4-4.27.0-new\mvp-amazon\backend
$env:SPRING_PROFILES_ACTIVE = "dev"
mvn spring-boot:run
```
- **API Base URL:** `http://localhost:8080/api/v1`
- **Swagger UI:** `http://localhost:8080/swagger-ui.html`
- **Health Check:** `http://localhost:8080/actuator/health`
- **H2 Console (`dev` only):** `http://localhost:8080/h2-console` (JDBC URL: `jdbc:h2:file:./data/amazon_mvp_dev;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;AUTO_SERVER=TRUE`, User: `sa`, Password: *(blank)*)

### 2.2 Start the Frontend (Port `4200`)
> **Windows Note:** Always invoke `ng.cmd` (or `npm start`) in PowerShell to avoid `ng.ps1` execution-policy blocks.
```powershell
cd C:\Users\techd\Documents\workspace-spring-tool-suite-4-4.27.0-new\mvp-amazon\frontend
npm install
npm start
# Or directly: .\node_modules\.bin\ng.cmd serve
```
- **Web App URL:** `http://localhost:4200`

### 2.4 Share a development preview with ngrok

Start the backend and Angular dev server using the commands above. The Angular proxy forwards `/api` requests to the backend on `localhost:8080`, so one frontend tunnel is enough for a normal browser demo. Because Spring receives the browser's forwarded `Origin`, add the exact current ngrok HTTPS origin to the backend CORS allowlist before starting it. For example:

```powershell
$env:SPRING_PROFILES_ACTIVE = "dev"
$env:CORS_ALLOWED_ORIGINS = "http://localhost:4200,http://127.0.0.1:4200,https://<your-current-ngrok-host>.ngrok-free.dev"
mvn spring-boot:run
```

Replace the placeholder with the exact HTTPS origin shown by ngrok (scheme and host only, no path or trailing slash). If the backend is already running, changing the environment variable does not update its CORS policy; restart only the backend process after setting it. Do not use `*` for this credentialed CORS policy. Then install ngrok, configure your account token once with `ngrok config add-authtoken <YOUR_NGROK_AUTHTOKEN>`, and run:

```powershell
ngrok http --host-header=rewrite 4200
```

Open the HTTPS forwarding URL printed by ngrok. This is a public URL; use only a temporary dev database and share the URL only with intended reviewers. Before exposing the admin flow, set `DEV_DEMO_ADMIN_PASSWORD` to a temporary secret of at least 16 characters (maximum 72 UTF-8 bytes) in the backend terminal before starting Spring Boot. The dev initializer stores its BCrypt hash; the override remains the account password in that database even after the environment variable is removed. Share it separately with the reviewer. Do not expose the default documented admin password on a public tunnel.

A separate backend tunnel (`ngrok http 8080`) is only needed when an external payment provider must reach a local webhook; it is not needed for simulator checkout. For current ngrok setup and agent-token syntax, see the [ngrok Windows guide](https://ngrok.com/download/windows) and [authtoken documentation](https://ngrok.com/docs/gateway/agent/authtokens).
### 2.3 Run Automated Verification Suites
```powershell
# Backend unit & integration tests
cd backend ; mvn test

# Frontend production build & unit tests
cd frontend ; .\node_modules\.bin\ng.cmd build ; .\node_modules\.bin\ng.cmd test --watch=false
```

---

## 3. Seeded Demo Accounts & 2FA Login Flow

Both seeded accounts have `two_factor_enabled = TRUE` (`V2__seed_data.sql`):

| Role | Email | Password |
| :--- | :--- | :--- |
| **Customer (Buyer)** | `buyer@amazonmvp.com` | `Buyer@123` |
| **Store Admin** | `admin@amazonmvp.com` | `Admin@123` |

### Logging In (UI or API)
1. Submit `POST /api/v1/auth/login` with email + password.
2. Because `app.auth.expose-dev-otp=true` in `dev`, the response includes `requires2fa: true`, `challengeId`, and `devOtpHint` (6-digit OTP, valid for 5 minutes).
3. In the Angular UI, the dev OTP hint is displayed on the 2FA verification screen. Enter the 6-digit code to call `POST /api/v1/auth/verify-2fa` and receive `accessToken` + `refreshToken`.

---

## 4. Payment Modes: Simulator and Razorpay

`PaymentService` simulates **Card (`CARD`)**, **UPI (`UPI`)**, **NetBanking (`NET_BANKING`)**, and **Cash on Delivery (`COD`)**:

1. **Create Order:** `POST /api/v1/orders` with shipping address and cart items â†’ creates order in `PAYMENT_PENDING` with server-computed product GST. Same-state supply uses CGST/SGST; inter-state supply uses IGST. Shipping is â‚¹0 if taxable subtotal â‰¥ â‚¹499, else â‚¹49.
2. **Initiate Payment:** `POST /api/v1/payments/initiate` with `orderId`, `paymentMethod`, and a unique `idempotencyKey`.
   - **`COD`:** Consumes the inventory hold created at checkout, transitions order to `CONFIRMED`, assigns `INV-{orderNumber}`, and marks payment `COLLECTION_PENDING`.
   - **`CARD` / `UPI` / `NET_BANKING`:** Returns `status: "OTP_REQUIRED"`, `transactionId`, and `devOtpHint` (6-digit OTP, 5-min TTL in `dev`); the checkout hold is extended through the OTP deadline.
3. **Verify / Simulate Outcome:** `POST /api/v1/payments/verify` with `transactionId`:
   - **Simulate Success:** Send `otpCode` matching `devOtpHint` and `simulateOutcome: "SUCCESS"` â†’ consumes held inventory (decrementing physical and reserved quantities once), transitions order to `PAID`, assigns `INV-{orderNumber}`, and marks payment `SUCCEEDED`.
   - **Simulate Failure:** Send `simulateOutcome: "FAILED"` â†’ marks this transaction `FAILED` (`"Payment declined by simulated gateway"`) and releases its held inventory. The order remains `PAYMENT_PENDING`; use **Retry Payment** to initiate a new transaction with a fresh idempotency key, which reacquires/extends the hold. Do not resubmit OTP verification for the terminal failed transaction.
   - **Production UI:** Development OTP hints and instant simulator success/failure buttons are hidden from production builds. Production OTP delivery requires the configured mail outbox/SMTP settings; use development/test profiles for simulator QA.
4. **Download GST Invoice:** Once order is `PAID`, `CONFIRMED`, `SHIPPED`, or `DELIVERED`, call `GET /api/v1/invoices/{orderId}/pdf` (or click **Download GST Invoice** in the UI) to download the OpenPDF A4 Tax Invoice.

---

## 5. Production Deployment (`prod` Profile + PostgreSQL)

### 5.1 Required Environment Variables
In `prod` (`application-prod.yml`), H2 console and `devOtpHint` are **disabled**, and PostgreSQL + strong secrets are mandatory:

| Variable | Example / Requirement |
| :--- | :--- |
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://<host>:5432/amazon_mvp` |
| `SPRING_DATASOURCE_USERNAME` | `amazon_mvp_app` |
| `SPRING_DATASOURCE_PASSWORD` | Strong secret from vault/env |
| `JWT_SECRET` | High-entropy 256-bit+ secret (never reuse dev default) |
| `CORS_ALLOWED_ORIGINS` | `https://shop.example.com` |
| `INVOICE_SELLER_NAME` | Registered seller name printed on tax invoices |
| `INVOICE_SELLER_GSTIN` | Seller GSTIN printed on tax invoices |
| `INVOICE_SELLER_ADDRESS` | Registered seller address printed on tax invoices |
| `INVOICE_HSN_REQUIRED_DIGITS` | Product HSN minimum; defaults to 6 in production and 0 in dev. Set according to the seller's applicable GST classification/turnover rules and populate catalog values before production checkout. |
| `BCRYPT_STRENGTH` | Optional; defaults to `12` in production |
| `AUTH_REQUESTS_PER_MINUTE` | Optional per-process limit for sensitive public endpoints; defaults to `30` |
| `DB_POOL_MAX` / `DB_POOL_MIN_IDLE` | Optional Hikari pool sizing values for the target database capacity |
| `SERVER_PORT` | `8080` |
| `SMTP_HOST` / `SMTP_PORT` | Authenticated SMTP relay; TLS submission port defaults to `587` |
| `SMTP_USERNAME` / `SMTP_PASSWORD` | SMTP relay credentials supplied from a secret manager |
| `OTP_EMAIL_FROM` | Verified sender address for login and payment verification codes |
| `OTP_OUTBOX_ENCRYPTION_KEY` | Legacy key under key ID `legacy`; keep during migration from V23 ciphertexts. It may be removed after no pending/processing outbox rows use that ID. |
| `OTP_OUTBOX_ACTIVE_KEY_ID` | Optional active encryption key ID; defaults to `legacy`. Never reuse an ID for different key material. |
| `OTP_OUTBOX_KEYRING` | Optional comma-separated `id:key-material` entries (minimum 32 characters per key). Add new keys here before setting the active ID; keep old entries until their pending/processing rows drain. |
| `OTP_OUTBOX_POLL_INTERVAL_MS` | Optional worker polling delay; defaults to `5000` milliseconds. |
| `RAZORPAY_ENABLED` | Optional; defaults to `false`. Set `true` to use real Razorpay Checkout; false preserves the local simulator. |
| `RAZORPAY_KEY_ID` / `RAZORPAY_KEY_SECRET` | Required only when enabled; provide through a secret manager/environment. The key ID is public checkout data; the secret stays server-side. |
| `RAZORPAY_WEBHOOK_SECRET` | Required for signed webhook verification; use the matching secret configured in Razorpay. |
| `RAZORPAY_API_BASE_URL` | Optional; defaults to `https://api.razorpay.com/v1`. |
| `BOOTSTRAP_ADMIN_EMAIL` / `BOOTSTRAP_ADMIN_PASSWORD` | Required only when no enabled admin exists; password must be 16+ characters, mixed case, contain a digit and symbol, and fit BCrypt's 72-byte limit |
| `BOOTSTRAP_ADMIN_FULL_NAME` | Optional initial administrator display name |

V17 disables the seeded `buyer@amazonmvp.com` and `admin@amazonmvp.com` accounts and deactivates V2 demo products, whose HSN classifications are unverified and whose initial review aggregates are synthetic. V18 adds indexes for scheduled auth credential cleanup. V19 enforces that each inventory reservation matches the referenced order line's order, product, and quantity. V20 reapplies invoice/order-line check constraints for databases migrated before those V12 checks were added. V21 adds unique Razorpay payment references and a durable webhook inbox; V22 adds a unique provider refund reference; V23 adds the encrypted OTP mail outbox; V24 adds audited COD collection events; V25 records user-scoped guest-cart merge keys so retried requests do not add quantities twice; V26 adds an encryption key ID to each OTP outbox row and preserves legacy ciphertext decryption during key rotation; V27 persists Razorpay refund dispatch attempts and retry leases. The `dev` profile re-enables demo fixtures only for local demos/tests. On a fresh production database, configure a unique bootstrap administrator email and strong secret before first start; the runner hashes the password and enables 2FA. Remove bootstrap credentials from the runtime environment after the first successful startup. Existing enabled production administrators are never overwritten. Add verified catalog items and tax classifications through the admin workflow before enabling sales.

Production login and payment OTP delivery uses the transactional outbox. The OTP challenge/payment and encrypted outbox row commit atomically; the worker sends through the configured SMTP relay with mandatory STARTTLS, outside the business transaction. Temporary delivery failures retry with bounded exponential delays (up to five attempts); permanent failures or expired codes become terminal `FAILED`/`EXPIRED` rows, retained for seven days. Delivery is at-least-once, so a crash after SMTP acceptance may produce a duplicate email. SMTP is deliberately not a readiness health check: temporary relay outages do not take catalog and order-read APIs out of service.

V26 adds `encryption_key_id` to each outbox row. V23 rows are tagged `legacy` and retain the original AES-GCM derivation/AAD so they remain decryptable. To rotate: (1) keep `OTP_OUTBOX_ENCRYPTION_KEY` set to the old secret, add a fresh ID and secret to `OTP_OUTBOX_KEYRING`, and set `OTP_OUTBOX_ACTIVE_KEY_ID` to the new ID; (2) deploy the same keyring and active ID to every replica; (3) wait until no `PENDING` or `PROCESSING` rows use the old ID, checking `SELECT encryption_key_id, status, COUNT(*) FROM otp_delivery_outbox GROUP BY encryption_key_id, status`; (4) remove the old key only after those rows have reached terminal state. The stable active key must be identical across replicas and backed up in the secret manager. Never change key material while retaining the same ID.

V6 invalidates existing refresh tokens and consumes pending 2FA challenges so plaintext bearer secrets are not retained. All users must authenticate again after that migration is applied.

Before applying V15 to an existing database, inventory any legacy PIN values. Correct these records from verified customer data; do not guess or silently transform a postal code:

```sql
SELECT id, user_id, postal_code
FROM addresses
WHERE NOT REGEXP_LIKE(postal_code, '^[1-9][0-9]{5}$');
```

V7 removes the obsolete plaintext OTP column from the unused legacy `payments` table. V8 invalidates pre-existing OTP-required payment transactions whose plaintext OTP is discarded and cancels their pending orders; V9 preserves inventory because the then-current implementation deducted stock at payment settlement. V10 adds database checks for commerce value ranges and OTP attempt counters. V11 widens derived order/payment/invoice amount columns to support accepted catalog price, quantity, and tax boundaries. V12 persists immutable invoice header and line snapshots, backfills legacy invoice lines and available buyer/address/tax data from retained orders, and adds database checks for line quantities and tax arithmetic. V13 repairs duplicate default addresses and enforces one default per user with portable check/unique constraints. V14 enforces optional HSN format at the database boundary. V15 enforces six-digit Indian PIN codes; preflight and correct any historical invalid rows before applying it. V16 adds atomic checkout inventory holds and their lifecycle ledger; legacy rows start with zero reserved inventory. V17 disables the two published demo accounts and deactivates V2 demo catalog rows; in `prod`, bootstrap an operational admin from environment secrets before first startup, while `dev` restores demo fixtures only for local use. V18 indexes bounded scheduled cleanup of expired 2FA challenges and refresh tokens (refresh tokens receive a 30-day replay-detection grace period). V19 adds a composite key/foreign key to ensure each reservation's order, product, and quantity match its referenced order line. V20 conditionally reapplies order-item and invoice-line checks for databases that predate those V12 constraints. V21 stores provider payment references and durable Razorpay webhook event IDs; V22 stores provider refund references; V23 stores encrypted OTP delivery jobs and indexes bounded dispatch/retention queries. Since legacy invoices did not record seller name/address, migrated records explicitly say those details were unavailable at original issuance. Historical HSN is taken from the current product record if available, since the old order line had no HSN snapshot. V6 invalidates refresh sessions and consumes outstanding 2FA challenges, so users authenticate again after upgrading.

The production rate limit is local to each application process. `FORWARDED_HEADERS_STRATEGY` defaults to `none`, so requests behind a reverse proxy share the proxy's address bucket unless trusted forwarded headers are enabled. Set `FORWARDED_HEADERS_STRATEGY=framework` only when the app is reachable exclusively through a trusted ingress that strips client-supplied `Forwarded`/`X-Forwarded-*` headers and writes canonical client addresses. Never enable forwarded-header handling on an app directly reachable from untrusted clients. Configure shared per-client limits at the ingress for multiple replicas; framework handling only corrects the address seen by this process and does not share counters across replicas.

Production exposes `/actuator/metrics` only to administrators. `app.otp.outbox.records` includes `pending`, `processing`, `delivered`, `expired`, and `failed` counts; `app.otp.outbox.oldest_pending_age_seconds` reports the oldest queued or leased job age. `app.razorpay.refunds.awaiting_provider_submission` and `app.razorpay.refunds.oldest_pending_age_seconds` track durable provider refund backlog, while `app.payment.reconciliation_required` counts payments needing manual review. Configure scrape/alert routing and thresholds in the deployment monitoring system. Remaining production limitations: configure and sandbox-test Razorpay credentials and webhook delivery before enabling `RAZORPAY_ENABLED`; until then the default simulator remains available. Refunds cover full eligible online-order cancellation; partial refunds and a double-entry accounting ledger are not implemented. Delivered COD orders can be reconciled by an administrator from the dashboard; the collector, time, and optional receipt reference are persisted, and the revenue KPI includes collected COD. Real login/payment email OTP delivery requires verified SMTP relay credentials and stable outbox encryption key configuration; V26 key rotation is documented and tested on H2 and PostgreSQL. V27 dispatches Razorpay refunds asynchronously from a durable payment record, retries transient failures up to eight times with backoff and a stable idempotency key, then moves exhausted work to admin reconciliation. V2 demo catalog examples are deactivated on production migration; populate verified products and HSN before enabling sales. Rate limits are per process, so multi-instance deployments need a trusted shared gateway/store. Search uses leading-wildcard `LIKE`; add a PostgreSQL trigram/full-text strategy and load-test before serving a large catalog.

For sandbox checkout, set `RAZORPAY_ENABLED=true` and inject test `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, and `RAZORPAY_WEBHOOK_SECRET` into the backend process. Configure the provider webhook URL as `https://<public-backend-host>/api/v1/payments/webhooks/razorpay` and subscribe to `payment.captured`, `payment.failed`, `refund.processed`, and `refund.failed`. Exercise successful capture, declined/abandoned payment, duplicate webhook delivery, amount/signature rejection, cancellation refund, and refund failure reconciliation before enabling live credentials. Never commit keys or paste secrets into project documentation.

### 5.2 Build & Run Artifacts
```powershell
# 1. Build backend fat JAR
cd backend ; mvn clean package -DskipTests
java -jar target/amazon-mvp-backend-1.0.0.jar --spring.profiles.active=prod

# 2. Build frontend static bundle
cd frontend ; .\node_modules\.bin\ng.cmd build --configuration production
# Serve frontend/dist/frontend/browser via Nginx/CDN with SPA fallback to index.html
```

---

## 6. Troubleshooting Quick Reference

| Symptom | Likely Cause | Resolution |
| :--- | :--- | :--- |
| `ng` blocked by PowerShell policy | `ng.ps1` restricted by ExecutionPolicy | Use `.\node_modules\.bin\ng.cmd` or `npm start`. |
| `H2` file lock on startup | Previous backend process still running | Stop existing Java process on port `8080` or delete stale `backend/data/*.lock.db`. |
| `401 Unauthorized` on API calls | Expired access token (1h default) or missing `Bearer` prefix | Re-authenticate or call `POST /api/v1/auth/refresh`. |
| `429 Too Many Requests` on auth/payment OTP calls | Per-process sensitive-endpoint limit reached | Wait for the `Retry-After` interval. For multi-instance deployments, also enforce shared limits at the trusted ingress. |
| `409 Conflict` on invoice download | Order is still in `PAYMENT_PENDING` or `CANCELLED` | Complete payment (`PAID` / `CONFIRMED`) before requesting `/api/v1/invoices/{orderId}/pdf`. |

## 7. Backend Integration Test Databases

For the current storefront/admin feature inventory and prioritized incomplete commerce workflows, see [FEATURE_GAP_AUDIT.md](FEATURE_GAP_AUDIT.md).

Run the full JUnit/integration suite against H2 for fast local feedback, then run it against PostgreSQL before accepting persistence changes. H2 compatibility mode does not guarantee PostgreSQL behavior. The full V1–V27 suite was re-run on 2026-12-10 with **336 tests across 38 test sets, zero failures/errors/skips** on H2 2.4.240 and PostgreSQL 18.7. This includes guest-cart merge idempotency, admin-only actuator metrics access, Razorpay simulator-stub integration flows and provider URL security checks, encrypted OTP outbox delivery/retry states, final-unit competing checkouts, concurrent last-admin changes, atomic multi-line reservations, payment retry and reconciliation, COD cash collection audit/idempotency, credential retention cleanup, dashboard analytics, admin archived-product recovery, forwarded-header spoof protection, and HSN policy/clear edge cases. Auth, cart/address/wishlist, catalog/review, and checkout/payment HTTP tests intentionally do not use a test-wide transaction so database commits, row locks, and request-to-request state match production behavior. The production-profile suite uses a separate H2 database by default; set `SPRING_PROD_TEST_DATASOURCE_URL`, `SPRING_PROD_TEST_DATASOURCE_DRIVER_CLASS_NAME`, `SPRING_PROD_TEST_DATASOURCE_USERNAME`, and `SPRING_PROD_TEST_DATASOURCE_PASSWORD` to run its SMTP/outbox scenario on a separate PostgreSQL database. See `BACKEND_AUDIT.md` for feature coverage and remaining production blockers.

```powershell
cd backend
mvn test
```

The `dev` profile points to a local file-backed H2 database. For a clean isolated H2 run that matches PostgreSQL semantics, override it with an in-memory database:

```powershell
$env:SPRING_DATASOURCE_URL = 'jdbc:h2:mem:amazon_mvp_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE'
$env:SPRING_DATASOURCE_DRIVER_CLASS_NAME = 'org.h2.Driver'
mvn test
```

To run the same suite against a dedicated local PostgreSQL test database, ensure PostgreSQL is running and create an empty database named `amazon_mvp_integration_test`. Set the local credentials through `POSTGRES_USER` and `POSTGRES_PASSWORD`, then run:

```powershell
$env:SPRING_DATASOURCE_URL = 'jdbc:postgresql://localhost:5432/amazon_mvp_integration_test'
$env:SPRING_DATASOURCE_DRIVER_CLASS_NAME = 'org.postgresql.Driver'
$env:SPRING_DATASOURCE_USERNAME = $env:POSTGRES_USER
$env:SPRING_DATASOURCE_PASSWORD = $env:POSTGRES_PASSWORD
mvn test
```

The suite runs Flyway migrations against that database. Use only a fresh, isolated test database, because tests insert fixture records and older schemas may have legacy values that fail newer migrations. Do not clean or reuse a database containing data you need. Both runs cover positive workflows, authorization and validation failures, boundary values, constraints/locking, and concurrency scenarios, including duplicate payment verification, one active payment challenge per order, idempotency request binding, and invalidating pending payments on customer or admin order cancellation. JPA mappings run with `open-in-view=false`, lazy associations, explicit fetch plans/projections for list/detail DTOs, optimistic versions for mutable records, and pessimistic locking for critical state changes; Hibernate validates rather than generates the migration-managed schema. PostgreSQL is the authoritative persistence check.

### Frontend test layers

Angular does not use JUnit. Use Jasmine/Karma for Angular unit tests (components, services, validators, and isolated UI behavior): `npm test -- --watch=false`. Use Playwright for browser-level integration tests against the running Angular app and Spring API (`npm run e2e`); these validate real navigation, authentication, form submission, persistence, and rendered results across the UI/API boundary. Keep positive, invalid-input, authorization, failure, and boundary scenarios in the appropriate layer. Latest verification (2026-12-10): **49/49 Jasmine/Karma specs pass**, production build succeeds, and **14/14 Playwright flows pass** against an isolated H2 backend and Angular server. The latest full backend suite passes 336/336 on both isolated H2 and fresh PostgreSQL 18.7. The latest Playwright run uses the redesigned UI and isolated H2 backend; these browser flows have not been run against PostgreSQL. Browser paths cover anonymous cart persistence/merge after sign-in, account/profile and saved-address create/default/edit/delete (including invalid phone/PIN), signup/2FA (including bad OTP and resend), anonymous/customer authorization guards and logout, storefront search/cart, wishlist/save-for-later/move-to-cart, review create/edit/delete and invalid rating, admin product create/edit/archive/restore and user role/status changes, CARD decline/retry/success and paid-order cancellation/refund-pending status, UPI and NetBanking payment success, a selected address snapshot, COD checkout/order history/timeline/invoice/cancellation, status filtering, and admin fulfillment through delivered COD collection. Backend JUnit/HTTP tests remain broader for exhaustive validation and concurrency. Live Razorpay checkout requires merchant sandbox credentials and is not included in the simulated payment browser flow.
### Browser-level frontend integration (Playwright)

Playwright tests use the real Angular dev server and a running backend. Start the backend with an isolated H2 database and the `dev` profile, then start Angular with the configured API proxy:

```powershell
# Terminal 1: backend from backend/
mvn spring-boot:run "-Dspring-boot.run.arguments=--spring.profiles.active=dev --spring.datasource.url=jdbc:h2:mem:amazon_mvp_e2e;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE --spring.datasource.driver-class-name=org.h2.Driver"

# Terminal 2: frontend from frontend/
npm run start -- --host 127.0.0.1 --port 4200 --proxy-config proxy.conf.json

# Terminal 3: frontend from frontend/
npm run e2e
```

The browser suite verifies buyer profile and saved-address lifecycle, registration/2FA recovery and role guards, search/cart, wishlist and review create/edit/delete, admin product creation and archive/edit/restore/user controls, invalid form inputs, CARD/UPI/NetBanking outcomes, payment retry/refund-pending state, COD checkout, invoice/timeline persistence, and admin COD cash collection. The latest 14-flow suite passed against an isolated H2 backend; a previous baseline ran browser flows against fresh H2 and PostgreSQL 18.7 databases. These flows cover critical end-to-end paths and do not claim exhaustive coverage of every API branch. It runs against isolated fresh dev databases; never enable demo credentials in production. Live Razorpay Checkout/webhook flows still require merchant sandbox credentials.
