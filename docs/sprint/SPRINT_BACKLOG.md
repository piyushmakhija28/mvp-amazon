# Sprint Backlog & Execution DAG
**Project:** Amazon MVP E-Commerce Platform (`mvp-amazon`)  
**Version:** 1.0.0  
**Date:** 2026-12-09  
**Methodology:** Agile Scrum with INVEST User Stories & Fibonacci Estimation  

---

## 1. Backlog Summary & Velocity Plan

| Sprint | Focus Area | Stories | Total Story Points |
| :--- | :--- | :--- | :--- |
| **Sprint 1** | Core Platform, Auth (JWT + 2FA/OTP), Flyway Seed & Product Catalog | `US-001` .. `US-006` | **26 pts** |
| **Sprint 2** | Cart, Wishlist, Saved Addresses, Checkout & Simulated Payment Gateway | `US-007` .. `US-012` | **29 pts** |
| **Sprint 3** | Order Timeline, OpenPDF GST Invoice, Admin Dashboard & Full Angular SPA | `US-013` .. `US-018` | **29 pts** |
| **Sprint 4** | Triad Unit/Slice Testing, E2E Verification & Release Hardening | `US-019` .. `US-021` | **13 pts** |
| **Total** | **Complete Amazon MVP** | **21 Stories** | **97 pts** |

---

## 2. Sprint Execution DAG

```mermaid
flowchart TD
    S0["US-001: Project Bootstrap, Flyway H2/PG & ApiResponseDto Envelope (5 pts)"]
    S1["US-002: User Registration, Login & JWT RBAC (5 pts)"]
    S2["US-003: Simulated 2FA/OTP Challenge & Verification (3 pts)"]
    S3["US-004: Flyway Catalog Seed (24+ Products) & Category Model (3 pts)"]
    S4["US-005: Catalog Search, Multi-Filter, Sort & Pagination API (5 pts)"]
    S5["US-006: Product Detail & Customer Reviews API (5 pts)"]

    S6["US-007: Persistent Shopping Cart & Stock Validation API (5 pts)"]
    S7["US-008: Wishlist & Cart <-> Wishlist Transfer API (3 pts)"]
    S8["US-009: Saved Delivery Addresses CRUD & Default Selection (3 pts)"]
    S9["US-010: Atomic Order Creation & Stock Deduction (5 pts)"]
    S10["US-011: Multi-Mode Simulated Payment Gateway (Card/UPI/NetBanking/COD) (8 pts)"]
    S11["US-012: Order Cancellation & Inventory Restoration (5 pts)"]

    S12["US-013: Order History & 7-Stage Status Timeline API (3 pts)"]
    S13["US-014: OpenPDF GST Invoice Generator (5 pts)"]
    S14["US-015: Admin Product CRUD, Order Status & KPI Dashboard API (5 pts)"]
    S15["US-016: Angular 19 Shell, Design Tokens, Header & Catalog/Detail UI (8 pts)"]
    S16["US-017: Angular Auth/2FA, Cart, Wishlist & Checkout/Payment UI (5 pts)"]
    S17["US-018: Angular Orders, PDF Download & Admin Dashboard UI (3 pts)"]

    S18["US-019: JUnit 5 + Mockito Triad Unit Tests for All Services (5 pts)"]
    S19["US-020: @WebMvcTest, @DataJpaTest & ApplicationContext Tests (5 pts)"]
    S20["US-021: Full-Stack Build & Live E2E API + UI Verification (3 pts)"]

    S0 --> S1
    S0 --> S3
    S1 --> S2
    S3 --> S4
    S4 --> S5

    S1 --> S6
    S3 --> S6
    S6 --> S7
    S1 --> S8
    S6 --> S9
    S8 --> S9
    S9 --> S10
    S9 --> S11
    S10 --> S12
    S10 --> S13
    S12 --> S14

    S0 --> S15
    S4 --> S15
    S5 --> S15
    S2 --> S16
    S7 --> S16
    S10 --> S16
    S15 --> S16
    S13 --> S17
    S14 --> S17
    S16 --> S17

    S11 --> S18
    S13 --> S18
    S14 --> S18
    S18 --> S19
    S17 --> S20
    S19 --> S20
```

---

## 3. Detailed Sprint Backlog (INVEST Stories)

### Sprint 1 — Foundation, Auth & Seeded Catalog (26 pts)

#### `US-001` — Spring Boot Foundation, Flyway & Standardized API Envelope
- **Story:** As a platform developer, I want a Spring Boot 4.1+ (Java 25) project with H2 PostgreSQL-mode + Flyway, JPA Auditing, DTO/Form separation, and `ApiResponseDto<T>` + `@RestControllerAdvice`, so that all endpoints share a consistent, zero-setup foundation.
- **SRS Trace:** `FR-025`, `NFR-003`, `NFR-004`, `NFR-005`, `NFR-010`
- **Story Points:** 5
- **INVEST Check:** Independent, Valuable, Estimable, Testable (`mvn test` context load + envelope contract).
- **Acceptance Criteria:**
  - `ApiResponseDto<T>` wraps all responses with `success`, `message`, `data`, `timestamp`, `errors`.
  - `GlobalExceptionHandler` maps validation, not-found, conflict, unauthorized, and forbidden exceptions cleanly.
  - H2 in PostgreSQL mode boots with zero external DB setup; `prod` profile targets PostgreSQL.

#### `US-002` — User Registration, Login & JWT RBAC
- **Story:** As a shopper or admin, I want to register an account and log in with email and password to receive a signed JWT, so that my identity and role (`ROLE_CUSTOMER` / `ROLE_ADMIN`) are securely enforced.
- **SRS Trace:** `FR-001`, `FR-002`, `FR-004`, `NFR-002`
- **Story Points:** 5
- **Dependencies:** `US-001`
- **Acceptance Criteria:**
  - `POST /api/v1/auth/register` hashes passwords with BCrypt and rejects duplicate emails with HTTP 409.
  - `POST /api/v1/auth/login` validates credentials and returns a signed HMAC-SHA256 JWT.
  - `/api/v1/admin/**` rejects non-admin tokens with HTTP 403.

#### `US-003` — Simulated 2FA / OTP Verification
- **Story:** As a security-conscious customer, I want to complete a simulated 6-digit OTP verification step during 2FA-enabled login, so that my account is protected against unauthorized access.
- **SRS Trace:** `FR-003`, `NFR-002`
- **Story Points:** 3
- **Dependencies:** `US-002`
- **Acceptance Criteria:**
  - `POST /api/v1/auth/send-otp` and `POST /api/v1/auth/verify-otp` generate and validate a 6-digit OTP with expiry.
  - Invalid or expired OTP returns HTTP 400/401; valid OTP returns verified JWT session.

#### `US-004` — Flyway Seeded Amazon Product Catalog (24+ Products)
- **Story:** As a shopper, I want the store to launch with 24+ realistic Amazon products across multiple categories, so that I can immediately browse a rich catalog without manual data entry.
- **SRS Trace:** `FR-005`, `NFR-003`
- **Story Points:** 3
- **Dependencies:** `US-001`
- **Acceptance Criteria:**
  - Flyway migration seeds >= 24 products across >= 5 categories (Electronics, Books, Home & Kitchen, Fashion, Appliances) plus seeded admin/customer demo accounts.

#### `US-005` — Catalog Search, Multi-Criteria Filter, Sort & Pagination
- **Story:** As a shopper, I want to search products by keyword, filter by category, price range, and minimum rating, and sort by price, rating, or newest, so that I can quickly find relevant products.
- **SRS Trace:** `FR-006`, `NFR-001`
- **Story Points:** 5
- **Dependencies:** `US-004`
- **Acceptance Criteria:**
  - `GET /api/v1/products` supports `q`, `category`, `minPrice`, `maxPrice`, `minRating`, `sort`, `page`, `size`.
  - Returns paginated `ProductSummaryDto` list within P95 < 200 ms.

#### `US-006` — Product Detail & Customer Reviews
- **Story:** As a shopper, I want to view full product specifications, stock availability, and customer reviews—and submit my own review when logged in—so that I can make informed purchasing decisions.
- **SRS Trace:** `FR-007`, `FR-008`
- **Story Points:** 5
- **Dependencies:** `US-005`
- **Acceptance Criteria:**
  - `GET /api/v1/products/{id}` returns `ProductDto` with gallery, specs, and reviews; unknown ID returns 404.
  - `POST /api/v1/products/{id}/reviews` persists rating (1–5) + comment and updates product average rating.

---

### Sprint 2 — Cart, Wishlist, Addresses & Checkout/Payment Gateway (29 pts)

#### `US-007` — Persistent Shopping Cart & Stock Validation
- **Story:** As a customer, I want my shopping cart to persist across sessions and validate available stock on every change, so that I never lose my selected items or order out-of-stock quantities.
- **SRS Trace:** `FR-009`, `FR-010`, `NFR-009`
- **Story Points:** 5
- **Dependencies:** `US-002`, `US-004`
- **Acceptance Criteria:**
  - `GET /api/v1/cart`, `POST /api/v1/cart/items`, `PUT /api/v1/cart/items/{itemId}`, `DELETE /api/v1/cart/items/{itemId}` work atomically.
  - Quantity > `stockQuantity` is rejected with HTTP 400/409.

#### `US-008` — Wishlist & Cart-Wishlist Transfer
- **Story:** As a customer, I want to save products to a Wishlist and move items between my Cart and Wishlist ("Save for Later" / "Move to Cart"), so that I can organize future purchases.
- **SRS Trace:** `FR-011`, `FR-012`
- **Story Points:** 3
- **Dependencies:** `US-007`
- **Acceptance Criteria:**
  - Wishlist add/remove/list endpoints are idempotent.
  - `POST /api/v1/cart/items/{itemId}/save-for-later` and `POST /api/v1/wishlist/{productId}/move-to-cart` transfer items cleanly.

#### `US-009` — Saved Delivery Addresses CRUD
- **Story:** As a customer, I want to save, edit, delete, and mark a default delivery address, so that checkout is fast and error-free.
- **SRS Trace:** `FR-013`, `FR-014`
- **Story Points:** 3
- **Dependencies:** `US-002`
- **Acceptance Criteria:**
  - `/api/v1/addresses` enforces user ownership and validates phone and 6-digit PIN/postal code.
  - Marking an address as default unsets previous default addresses for that user.

#### `US-010` — Atomic Order Creation & Stock Deduction
- **Story:** As a customer, I want to place an order from my cart using a saved address with locked prices, GST calculation, and atomic stock deduction, so that my purchase is reliably recorded.
- **SRS Trace:** `FR-015`, `NFR-009`
- **Story Points:** 5
- **Dependencies:** `US-007`, `US-009`
- **Acceptance Criteria:**
  - `POST /api/v1/orders` validates non-empty cart and address ownership, deducts stock inside `@Transactional`, creates `Order` (`PLACED`), and clears cart.

#### `US-011` — Multi-Mode Simulated Payment Gateway
- **Story:** As a customer, I want to pay using Card, UPI, NetBanking, or COD with a realistic simulated OTP/Success/Failure flow, so that I can test and experience complete checkout authorization.
- **SRS Trace:** `FR-016`, `FR-017`, `NFR-009`
- **Story Points:** 8
- **Dependencies:** `US-010`
- **Acceptance Criteria:**
  - `POST /api/v1/payments/initiate` supports `CARD`, `UPI`, `NET_BANKING`, `COD`.
  - `POST /api/v1/payments/verify` verifies the issued OTP; success -> `SUCCEEDED` + order `PAID`; simulated failure -> `FAILED` with the order remaining retryable.

#### `US-012` — Order Cancellation & Inventory Restoration
- **Story:** As a customer, I want to cancel an unshipped order and have the system restore product inventory automatically, so that I am not charged for cancelled items and stock remains accurate.
- **SRS Trace:** `FR-018`, `NFR-009`
- **Story Points:** 5
- **Dependencies:** `US-010`
- **Acceptance Criteria:**
  - `POST /api/v1/orders/{id}/cancel` transitions `PLACED`/`CONFIRMED` orders to `CANCELLED` and restores `stockQuantity`.
  - Cancelling `SHIPPED` or `DELIVERED` orders returns HTTP 409.

---

### Sprint 3 — Orders, GST PDF Invoice, Admin & Angular 19 SPA (29 pts)

#### `US-013` — Order History & 7-Stage Status Timeline
- **Story:** As a customer, I want to view my paginated order history and inspect a timestamped 7-stage fulfillment timeline, so that I can track my deliveries.
- **SRS Trace:** `FR-019`, `FR-020`
- **Story Points:** 3
- **Dependencies:** `US-011`
- **Acceptance Criteria:**
  - `GET /api/v1/orders` and `GET /api/v1/orders/{id}` return customer-owned orders with timeline milestones (`PLACED` .. `DELIVERED` / `CANCELLED`).

#### `US-014` — Downloadable OpenPDF GST Invoice
- **Story:** As a customer, I want to download a formatted GST-compliant PDF invoice for my order, so that I have an official tax receipt.
- **SRS Trace:** `FR-021`, `NFR-001`
- **Story Points:** 5
- **Dependencies:** `US-011`
- **Acceptance Criteria:**
  - `GET /api/v1/invoices/{orderId}/pdf` streams a valid `application/pdf` document containing invoice number, seller/buyer info, HSN, CGST/SGST/IGST breakdown, and grand total.

#### `US-015` — Admin Product CRUD, Order Status & KPI Dashboard API
- **Story:** As an administrator, I want endpoints to manage products, advance order statuses, and view revenue/low-stock KPIs, so that I can operate the store.
- **SRS Trace:** `FR-022`, `FR-023`, `FR-024`, `FR-004`
- **Story Points:** 5
- **Dependencies:** `US-013`
- **Acceptance Criteria:**
  - `/api/v1/admin/products/**`, `/api/v1/admin/orders/**`, and `/api/v1/admin/dashboard` enforce `ROLE_ADMIN` and persist updates immediately.

#### `US-016` — Angular 19 Shell, Design Tokens, Header & Catalog/Detail UI
- **Story:** As a shopper, I want an Amazon-inspired responsive Angular 19 SPA with the signature dark navy header, search bar, category strips, catalog filters, and product detail page, so that browsing feels familiar and fast.
- **SRS Trace:** `FR-005`, `FR-006`, `FR-007`, `FR-008`, `NFR-006`, `NFR-007`
- **Story Points:** 8
- **Dependencies:** `US-001`, `US-005`, `US-006`
- **Acceptance Criteria:**
  - Standalone components + Signals + `"strict": true` TypeScript (zero `any`).
  - Design tokens (`#131921`, `#232F3E`, `#FF9900`, `#EAEDED`, `#FFFFFF`) applied with WCAG AA contrast.

#### `US-017` — Angular Auth/2FA, Cart, Wishlist & Checkout/Payment Gateway UI
- **Story:** As a customer, I want to sign in with the 2FA/OTP modal, manage my cart/wishlist, select a saved address, and complete payment via Card/UPI/NetBanking/COD tabs, so that I can complete purchases end-to-end in the browser.
- **SRS Trace:** `FR-001`..`FR-003`, `FR-009`..`FR-017`, `NFR-006`
- **Story Points:** 5
- **Dependencies:** `US-003`, `US-008`, `US-011`, `US-016`
- **Acceptance Criteria:**
  - JWT interceptor attaches Bearer token; auth guard protects checkout/account routes.
  - Payment gateway UI supports all 4 modes and displays simulated OTP prompt + success/failure feedback.

#### `US-018` — Angular Orders, PDF Invoice Download & Admin Dashboard UI
- **Story:** As a customer or admin, I want to view order timelines, download GST PDF invoices, and manage products/orders from the Admin Dashboard UI, so that post-purchase and admin workflows are seamless.
- **SRS Trace:** `FR-018`..`FR-024`, `NFR-006`
- **Story Points:** 3
- **Dependencies:** `US-014`, `US-015`, `US-017`
- **Acceptance Criteria:**
  - Clicking "Download GST Invoice" triggers browser PDF download from `/api/v1/invoices/{orderId}/pdf`.
  - Admin Dashboard displays KPIs, product CRUD modal/form, and order status progression controls.

---

### Sprint 4 — QA Triad Testing, E2E Verification & Hardening (13 pts)

#### `US-019` — JUnit 5 + Mockito Triad Unit Tests
- **Story:** As a QA engineer, I want Positive, Negative, and Edge-Case (`*UnitTest`) suites for every Spring Boot service, so that business logic and boundary conditions are thoroughly verified.
- **SRS Trace:** `NFR-008`, `NFR-009`
- **Story Points:** 5
- **Dependencies:** `US-012`, `US-014`, `US-015`
- **Acceptance Criteria:**
  - Every service has dedicated Positive, Negative, and Edge-Case tests using Mockito without real DB overhead.

#### `US-020` — Slice & Integration Tests (`@WebMvcTest`, `@DataJpaTest`, `AmazonMvpApplicationTest`)
- **Story:** As a QA engineer, I want controller slice tests, repository slice tests, and full application context tests, so that HTTP serialization, security rules, and JPA queries are verified.
- **SRS Trace:** `NFR-008`, `NFR-010`
- **Story Points:** 5
- **Dependencies:** `US-019`
- **Acceptance Criteria:**
  - `mvn test` passes 100% with zero skipped or failing tests.

#### `US-021` — Full-Stack Build & Live E2E Verification
- **Story:** As a release engineer, I want to verify `mvn test`, `ng.cmd build`, and live end-to-end API + UI flows (including GST PDF download), so that the Amazon MVP is confirmed production-demo ready.
- **SRS Trace:** `FR-001`..`FR-025`, `NFR-001`..`NFR-010`
- **Story Points:** 3
- **Dependencies:** `US-018`, `US-020`
- **Acceptance Criteria:**
  - Backend builds and passes all tests; Angular production build succeeds with zero errors; live E2E smoke check passes across Auth -> Catalog -> Cart -> Checkout -> Payment -> PDF Invoice -> Admin.

---

## 4. Definition of Done (DoD)
A story is **Done** only when all of the following gates pass:
1. **Code & Contracts:** Matches `docs/srs/SRS.md` and `docs/api/openapi.yaml` (`ApiResponseDto<T>`, `*Form` vs `*Dto`).
2. **Documentation Standard:** Strict Level 2.2 Docstrings-Only (`12-docstrings-only.md`) — Javadoc/TSDoc on all public/protected classes & methods, zero inline narration comments, UTF-8 without BOM.
3. **Type & Compile Safety:** `mvn test-compile` / `ng.cmd build` succeeds with zero errors; TypeScript `"strict": true` with zero `any`.
4. **Testing:** Triad unit tests (Positive, Negative, Edge-Case) and slice tests pass with 100% green `mvn test`.
5. **Security:** RBAC, BCrypt, JWT, parameterized queries, and CORS verified.
