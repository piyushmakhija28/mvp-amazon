# Software Requirements Specification (IEEE-830)
**Project:** Amazon MVP E-Commerce Platform (`mvp-amazon`)  
**Version:** 1.0.0  
**Date:** 2026-12-09  
**Status:** Baseline Approved  

---

## 1. Purpose
The **Amazon MVP (`mvp-amazon`)** Software Requirements Specification (SRS) defines the complete functional, non-functional, interface, and acceptance requirements for a full-stack Amazon-inspired e-commerce platform. Built with a **Spring Boot 4.1+ (Java 25)** enterprise backend and an **Angular 20.3+ Standalone SPA** frontend, the system enables customers to register and authenticate securely (JWT + simulated 2FA/OTP), browse and search a seeded product catalog, manage persistent carts and wishlists, maintain delivery addresses, complete checkout through a realistic multi-mode simulated payment gateway (Card, UPI, NetBanking, COD), track order status timelines, and download GST-compliant PDF invoices, while empowering administrators to manage products and order fulfillment via a lightweight dashboard.

### 1.1 Intended Audience
- **Solution & UML Architects:** System boundaries, domain models, and API contracts.
- **Backend Engineers:** Spring Boot services, Flyway schemas, DTO/Form separation, and security enforcement.
- **Frontend Engineers:** Angular 20.3+ Signals state, components, and Amazon-inspired design token implementation.
- **QA Engineers:** Triad test suite design (Positive, Negative, Edge-Case) and E2E verification criteria.

### 1.2 Definitions, Acronyms, and Abbreviations
| Term | Definition |
| :--- | :--- |
| **API** | Application Programming Interface (`/api/v1/**`) |
| **COD** | Cash on Delivery |
| **DTO** | Data Transfer Object (outbound response model) |
| **Form** | Inbound request payload model (`*CreateForm`, `*UpdateForm`) |
| **GST** | Goods and Services Tax (CGST / SGST / IGST) |
| **JWT** | JSON Web Token (Bearer authentication) |
| **OTP** | One-Time Password (simulated 2FA & payment verification) |
| **RBAC** | Role-Based Access Control (`ROLE_CUSTOMER`, `ROLE_ADMIN`) |
| **SPA** | Single-Page Application |
| **UPI** | Unified Payments Interface |

---

## 2. Scope
### 2.1 System Overview
`mvp-amazon` is a self-contained, zero-setup-capable e-commerce MVP designed for local development (H2 in PostgreSQL compatibility mode with Flyway) and production readiness (PostgreSQL 16+). It delivers an end-to-end retail shopping lifecycle:
1. **Identity & Access:** Registration, login, JWT issuance, simulated 2FA/OTP verification, and role-based authorization.
2. **Product Discovery:** 24+ pre-seeded products across multiple categories, full-text/keyword search, multi-criteria filtering, sorting, product detail views, and customer reviews.
3. **Pre-Purchase Engagement:** Persistent server-side shopping cart with stock validation, wishlist ("Save for Later"), and saved delivery addresses.
4. **Checkout & Simulated Payments:** Atomic order creation, multi-mode simulated payment gateway (Card, UPI, NetBanking, COD) with configurable OTP/Success/Fail outcomes, and order cancellation with stock restoration.
5. **Post-Purchase & Fulfillment:** Order history, 7-stage status timeline, downloadable OpenPDF GST invoice, and Admin CRUD + order status management.

### 2.2 User Classes and Characteristics
| User Class | Role | Capabilities |
| :--- | :--- | :--- |
| **Guest** | Unauthenticated | Browse catalog, search/filter/sort products, view product details & reviews, register, login. |
| **Customer** | `ROLE_CUSTOMER` | All Guest capabilities plus 2FA/OTP verification, Cart, Wishlist, Saved Addresses, Checkout, Payment Gateway, Order History, Cancel Order, Download GST PDF Invoice, Submit Reviews. |
| **Administrator** | `ROLE_ADMIN` | All Customer capabilities plus Admin Dashboard KPIs, Product Create/Update/Deactivate, Stock management, and Order Status progression across all customer orders. |

### 2.3 Operating Environment & Constraints
- **Backend Runtime:** Java 25, Spring Boot 4.1+, Maven, Spring Security, Spring Data JPA, Flyway, OpenPDF, Springdoc OpenAPI 3.2.x.
- **Database:** H2 (PostgreSQL compatibility mode) for zero-setup local dev/test; PostgreSQL 16+ for production.
- **Frontend Runtime:** Angular 20.3+ (Standalone Components, Signals), TypeScript (`"strict": true`), SCSS/CSS design tokens.
- **Coding & Architecture Standards:** Strict DTO/Form separation (`15-dto-form-separation.md`), unified `ApiResponseDto<T>` envelope (`17-api-response-wrapper.md`), Javadoc/TSDoc docstrings-only (`12-docstrings-only.md`), UTF-8 without BOM.

---

## 3. Requirements

### 3.1 Functional Requirements

#### Authentication & Identity
**FR-001:** The system SHALL allow new users to register an account by providing a unique email address, password, full name, and phone number, storing passwords hashed with BCrypt.
- Priority: High
- Source: PRD / BRD
- Added: 2026-12-09

**FR-002:** The system SHALL authenticate registered users via email and password and issue a signed JWT containing user identity and assigned roles (`ROLE_CUSTOMER` or `ROLE_ADMIN`).
- Priority: High
- Source: PRD / BRD
- Added: 2026-12-09

**FR-003:** The system SHALL support a simulated 2FA/OTP verification workflow where a 6-digit OTP is generated and validated before completing 2FA-protected login or sensitive verification steps.
- Priority: High
- Source: PRD / ADR-002
- Added: 2026-12-09

**FR-004:** The system SHALL enforce Role-Based Access Control (RBAC) on all protected endpoints, restricting `/api/v1/admin/**` to `ROLE_ADMIN` and customer-specific resources to the authenticated resource owner.
- Priority: High
- Source: PRD / Security Standards
- Added: 2026-12-09

#### Catalog, Search, Filter & Reviews
**FR-005:** The system SHALL initialize a seeded catalog of at least 24 realistic Amazon-style products across multiple categories (e.g., Electronics, Books, Home & Kitchen, Fashion, Appliances) via Flyway database migrations.
- Priority: High
- Source: PRD / Backend Spec
- Added: 2026-12-09

**FR-006:** The system SHALL allow users to search products by keyword, receive autocomplete suggestions, filter by category, brand, price range, minimum rating, and stock availability, and sort results by price (ascending/descending), average rating, or newest with server-side pagination.
- Priority: High
- Source: PRD / OpenAPI
- Added: 2026-12-09

**FR-007:** The system SHALL provide a Product Detail view displaying product title, brand, description, specifications, image gallery, unit price, discount/MRP, product GST rate, HSN code, stock availability, and category metadata.
- Priority: High
- Source: PRD / UI Spec
- Added: 2026-12-09

**FR-008:** The system SHALL allow authenticated customers to submit a rating (1â€“5) and text review for a product, and automatically recalculate the product's aggregate average rating and review count.
- Priority: Medium
- Source: PRD / OpenAPI
- Added: 2026-12-09

#### Shopping Cart & Wishlist
**FR-009:** The system SHALL maintain a persistent server-side shopping cart per authenticated customer supporting add item, update item quantity, remove item, clear cart, and real-time subtotal, product-configured GST, delivery fee, and grand-total calculation.
- Priority: High
- Source: PRD / OpenAPI
- Added: 2026-12-09

**FR-010:** The system SHALL validate product stock availability on every cart addition or quantity update and reject requests exceeding available inventory with a clear validation error.
- Priority: High
- Source: PRD / Backend Spec
- Added: 2026-12-09

**FR-011:** The system SHALL allow authenticated customers to manage a persistent Wishlist (add product, remove product, list wishlist items).
- Priority: Medium
- Source: PRD / OpenAPI
- Added: 2026-12-09

**FR-012:** The system SHALL support one-click transitions between Cart and Wishlist ("Save for Later" from Cart to Wishlist, and "Move to Cart" from Wishlist to Cart).
- Priority: Medium
- Source: PRD / Frontend Spec
- Added: 2026-12-09

#### Saved Delivery Addresses
**FR-013:** The system SHALL allow authenticated customers to create, read, update, and delete saved delivery addresses with validation for recipient name, phone, street address, optional landmark, city, state, and postal/PIN code.
- Priority: High
- Source: PRD / OpenAPI
- Added: 2026-12-09

**FR-014:** The system SHALL allow customers to mark one saved address as their default delivery address and select any saved address during checkout.
- Priority: Medium
- Source: PRD / Frontend Spec
- Added: 2026-12-09

#### Checkout & Simulated Payment Gateway
**FR-015:** The system SHALL create an order atomically from the customer's active cart and selected delivery address, locking unit prices, computing GST (18% or product-configured rate), and deducting product stock within a single database transaction.
- Priority: High
- Source: PRD / Backend Spec
- Added: 2026-12-09

**FR-016:** The system SHALL provide a realistic simulated Payment Gateway supporting four payment modes: Credit/Debit Card, UPI, NetBanking, and Cash on Delivery (COD).
- Priority: High
- Source: PRD / ADR-003
- Added: 2026-12-09

**FR-017:** The system SHALL simulate payment authorization with an expiring OTP challenge. In development, the generated OTP may be returned as a test hint; production must not expose it. A valid OTP transitions payment to `SUCCEEDED` and order to `PAID`; a simulated gateway failure transitions payment to `FAILED` while leaving the order retryable in `PAYMENT_PENDING`.
- Priority: High
- Source: PRD / ADR-003
- Added: 2026-12-09

**FR-018:** The system SHALL allow customers to cancel orders in `PLACED` or `CONFIRMED` status and automatically restore deducted product stock quantities.
- Priority: Medium
- Source: PRD / Backend Spec
- Added: 2026-12-09

#### Order History, Status Timeline & GST PDF Invoice
**FR-019:** The system SHALL display paginated Order History and full Order Detail views for the authenticated customer, including itemized line items, shipping address snapshot, and payment transaction metadata.
- Priority: High
- Source: PRD / OpenAPI
- Added: 2026-12-09

**FR-020:** The system SHALL track and display a timestamped Order Status Timeline across implemented states: `PLACED`, `PAYMENT_PENDING`, `PAID`, `CONFIRMED`, `SHIPPED`, `DELIVERED`, and `CANCELLED`. `PACKED` and `OUT_FOR_DELIVERY` remain future workflow states until backend transitions and fulfillment integrations are implemented.
- Priority: High
- Source: PRD / UI Spec
- Added: 2026-12-09

**FR-021:** The system SHALL generate and stream a downloadable GST-compliant PDF invoice (`application/pdf`) using OpenPDF for any confirmed/paid order, containing invoice number, order ID, seller/buyer details, itemized HSN/taxable value, CGST/SGST/IGST breakdown, and grand total.
- Priority: High
- Source: PRD / Backend Spec
- Added: 2026-12-09

#### Admin Dashboard & API Platform
**FR-022:** The system SHALL allow administrators (`ROLE_ADMIN`) to create new products, update existing product details/pricing/stock, and deactivate products.
- Priority: High
- Source: PRD / OpenAPI
- Added: 2026-12-09

**FR-023:** The system SHALL allow administrators (`ROLE_ADMIN`) to view all platform orders, filter by order status, and advance order status along the fulfillment timeline.
- Priority: High
- Source: PRD / OpenAPI
- Added: 2026-12-09

**FR-024:** The system SHALL provide an Admin Dashboard KPI summary endpoint and UI displaying total revenue, total orders, active product count, and low-stock product alerts.
- Priority: Medium
- Source: PRD / Frontend Spec
- Added: 2026-12-09

**FR-025:** The system SHALL wrap all REST API responses in a standardized `ApiResponseDto<T>` envelope (`success`, `message`, `data`, `timestamp`, `errors`) and handle all exceptions through a centralized `@RestControllerAdvice` handler.
- Priority: High
- Source: Architecture / Rule 17
- Added: 2026-12-09

---

### 3.2 Non-Functional Requirements

**NFR-001 (Performance & Latency):** Catalog search, filter, and cart read endpoints SHALL respond within 200 ms at P95, and checkout/OpenPDF invoice generation SHALL complete within 500 ms at P95 under nominal local load.
- Category: Performance
- Priority: High

**NFR-002 (Security & Data Protection):** Passwords SHALL be hashed using BCrypt (strength >= 10), JWTs SHALL be signed with HMAC-SHA256 with configurable expiration, all SQL queries SHALL use parameterized JPA/Hibernate bindings, and CORS SHALL enforce an explicit origin allowlist.
- Category: Security
- Priority: High

**NFR-003 (Zero-Setup Database Portability):** The persistence layer SHALL run out-of-the-box on H2 in PostgreSQL compatibility mode with Flyway migrations and switch to PostgreSQL 16+ solely via Spring profile/environment configuration without SQL rewrites.
- Category: Portability
- Priority: High

**NFR-004 (API Contract & DTO/Form Separation):** All REST controllers SHALL strictly separate inbound `*CreateForm` / `*UpdateForm` request models from outbound `*Dto` / `*SummaryDto` response models, matching `docs/api/openapi.yaml` (OpenAPI 3.1.0).
- Category: Maintainability
- Priority: High

**NFR-005 (Code Quality & Docstrings-Only Standard):** All public/protected Java and TypeScript classes, interfaces, and methods SHALL include Javadoc/TSDoc contract documentation, contain zero inline narration comments, and be encoded in UTF-8 without BOM.
- Category: Maintainability
- Priority: High

**NFR-006 (Frontend Type Safety & Reactive State):** The Angular 20.3+ SPA SHALL use standalone components, Signals for reactive state, TypeScript `"strict": true` with zero `any` types, and feature-based `core/`, `shared/`, and `features/` packaging.
- Category: Maintainability
- Priority: High

**NFR-007 (Accessibility & Responsive UI):** The frontend SHALL adhere to WCAG 2.1 AA contrast ratios using the Amazon-inspired token palette (`#131921`, `#232F3E`, `#FF9900`, `#EAEDED`, `#FFFFFF`), semantic HTML, ARIA attributes, and responsive mobile/tablet/desktop breakpoints.
- Category: Usability / Accessibility
- Priority: Medium

**NFR-008 (Testability & Triad Coverage):** Every backend service SHALL be covered by JUnit 5 + Mockito Triad unit tests (Positive, Negative, Edge-Case), complemented by `@WebMvcTest` controller slices, `@DataJpaTest` repository slices, and `AmazonMvpApplicationTest`.
- Category: Testability
- Priority: High

**NFR-009 (Transactional Integrity):** All multi-step state mutations (checkout stock deduction, order cancellation stock restoration, payment capture) SHALL execute inside service-layer `@Transactional` boundaries to prevent partial writes or overselling.
- Category: Reliability
- Priority: High

**NFR-010 (Observability & Error Hygiene):** Unhandled exceptions and validation failures SHALL return structured `ApiResponseDto` error payloads with appropriate HTTP status codes (400, 401, 403, 404, 409, 422, 500) without exposing internal stack traces.
- Category: Reliability / Security
- Priority: High

---

### 3.3 External Interface Requirements
- **User Interface:** Angular 20.3+ SPA served on `http://localhost:4200` featuring Amazon-style Header (search bar, category selector, cart badge, wishlist link, account menu, admin link), Home/Catalog grid, Product Detail page, Auth & 2FA/OTP modal, Cart/Wishlist view, Multi-tab Checkout & Payment Gateway UI, Order Timeline & PDF download, and Admin Dashboard.
- **REST API Interface:** JSON over HTTPS/HTTP at `http://localhost:8080/api/v1/**` documented via OpenAPI 3.1.0 (`docs/api/openapi.yaml`), plus binary `application/pdf` stream on `/api/v1/invoices/{orderId}/pdf`.
- **Database Interface:** JDBC via Spring Data JPA / Hibernate 6+ and Flyway schema versioning (`V1__*.sql`, `V2__*.sql`).

---

## 4. Acceptance Criteria

**AC-001:** Given valid registration details (`email`, `password`, `fullName`, `phone`), `POST /api/v1/auth/register` returns HTTP 201 with `UserDto` (excluding password hash), and duplicate emails return HTTP 409.

**AC-002:** Given valid credentials, `POST /api/v1/auth/login` returns HTTP 200 with a valid JWT token (or 2FA challenge if enabled); invalid credentials return HTTP 401.

**AC-003:** Given a pending 2FA session, `POST /api/v1/auth/verify-otp` with the valid 6-digit simulated OTP returns HTTP 200 with a verified JWT; an invalid or expired OTP returns HTTP 401/400.

**AC-004:** Accessing `/api/v1/admin/**` without `ROLE_ADMIN` returns HTTP 403; accessing `/api/v1/orders/{id}` belonging to another user returns HTTP 403/404.

**AC-005:** On fresh startup with empty H2 database, Flyway runs cleanly and seeds >= 24 products across >= 5 categories visible via `GET /api/v1/products`.

**AC-006:** `GET /api/v1/products?q=echo&category=Electronics&minPrice=1000&maxPrice=10000&sort=price,asc&page=0&size=12` returns accurately filtered, sorted, and paginated `ProductSummaryDto` items.

**AC-007:** `GET /api/v1/products/{id}` returns full `ProductDto` including specifications, image URLs, stock count, and rating summary; unknown ID returns HTTP 404.

**AC-008:** Authenticated `POST /api/v1/products/{id}/reviews` persists the review and updates the product's `averageRating` and `reviewCount` immediately.

**AC-009:** Authenticated `POST /api/v1/cart/items`, `PUT /api/v1/cart/items/{itemId}`, `DELETE /api/v1/cart/items/{itemId}`, and `GET /api/v1/cart` persist changes in the database and return accurate line totals and cart subtotal.

**AC-010:** Attempting to add or update a cart item quantity greater than `product.stockQuantity` returns HTTP 409/400 with an insufficient-stock message without modifying cart state.

**AC-011:** Authenticated `POST /api/v1/wishlist/{productId}`, `DELETE /api/v1/wishlist/{productId}`, and `GET /api/v1/wishlist` manage and return saved wishlist items idempotently.

**AC-012:** Triggering "Save for Later" removes the item from Cart and adds it to Wishlist; "Move to Cart" removes it from Wishlist and adds it to Cart (subject to stock validation).

**AC-013:** Authenticated `/api/v1/addresses` CRUD endpoints validate required fields (including 6-digit PIN/postal code) and isolate addresses per user.

**AC-014:** Setting an address as default clears `isDefault` on previous addresses for that user and pre-selects it on the Checkout page.

**AC-015:** `POST /api/v1/orders` with a valid `addressId` creates an `Order` in `PLACED` state, creates `OrderItem` snapshots, deducts `stockQuantity` atomically, and clears the user's cart; empty cart returns HTTP 400.

**AC-016:** `POST /api/v1/payments/initiate` accepts `CARD`, `UPI`, `NET_BANKING`, or `COD` mode with validated method-specific metadata and returns a `PaymentTransactionDto` in `OTP_REQUIRED` for online methods or `SUCCEEDED` for COD.

**AC-017:** `POST /api/v1/payments/verify` with the issued development OTP (or a delivered production OTP) marks payment `SUCCEEDED` and order `PAID`; simulated failure marks payment `FAILED` and leaves the order retryable. Invalid, expired, replayed, and over-attempt OTP challenges are rejected.

**AC-018:** `POST /api/v1/orders/{id}/cancel` transitions an eligible order to `CANCELLED` and increments each product's `stockQuantity` by the ordered quantity; cancelling a `SHIPPED`/`DELIVERED` order returns HTTP 409.

**AC-019:** `GET /api/v1/orders` returns paginated customer order summaries sorted newest-first, and `GET /api/v1/orders/{id}` returns full itemized order and payment details.

**AC-020:** Order detail API and UI display all timeline stages (`PLACED` through `DELIVERED`/`CANCELLED`) with timestamps for completed milestones.

**AC-021:** `GET /api/v1/invoices/{orderId}/pdf` returns HTTP 200 with `Content-Type: application/pdf`, `Content-Disposition: attachment`, and a valid non-empty PDF stream parseable as a GST invoice.

**AC-022:** `POST /api/v1/admin/products`, `PUT /api/v1/admin/products/{id}`, and `DELETE /api/v1/admin/products/{id}` create, update, and deactivate products and reflect changes immediately in the catalog.

**AC-023:** `GET /api/v1/admin/orders` and `PATCH /api/v1/admin/orders/{id}/status` allow admins to filter orders and advance status transitions while recording timeline timestamps.

**AC-024:** `GET /api/v1/admin/dashboard` returns accurate aggregated revenue, order counts, active product count, and low-stock product list, rendered in the Admin Dashboard UI.

**AC-025:** Every JSON endpoint returns `{ "success": boolean, "message": string, "data": T, "timestamp": ISO8601, "errors": [...] }` and global exception handling maps domain/validation exceptions cleanly.

---

## 5. Out of Scope
The following capabilities are explicitly excluded from the `mvp-amazon` MVP to prevent scope creep:
1. **Real Payment Gateway Integration:** Live Stripe, Razorpay, or PCI-DSS card vaulting (replaced by realistic simulated gateway).
2. **Third-Party Logistics & Courier Webhooks:** Live FedEx/Delhivery/BlueDart tracking APIs (replaced by admin-driven status progression).
3. **Multi-Vendor Seller Portal:** Independent third-party seller onboarding, payouts, and split settlements.
4. **Real-Time Email/SMS Delivery:** External SMTP/Twilio integration for OTPs and order alerts (OTPs are returned/logged in simulated mode).
5. **Cloud Storage / CDN Upload Pipeline:** S3/GCS binary image upload service (products use curated/seeded image URLs).
6. **Microservices Decomposition:** Multi-service Kafka/gRPC event bus (implemented as a clean modular monolith).

---

## 6. Change Log
| Date | Version | Task | Change Summary | Status |
| :--- | :--- | :--- | :--- | :--- |
| 2026-12-09 | 1.0.0 | Initial Baseline SRS | Created complete IEEE-830 SRS with FR-001..FR-025, NFR-001..NFR-010, AC-001..AC-025, and Out of Scope | âœ… Done |
