# Product Requirements Document (PRD) â€” Amazon MVP E-Commerce Platform

**Document ID:** `PRD-AMZN-MVP-001`  
**Version:** `1.0.0`  
**Status:** `Approved for Solution Architecture`  
**Upstream Reference:** `docs/brd/BRD.md` (`BRD-AMZN-MVP-001`)  
**Authors:** Product Management & Business Analysis (`product-manager-agent`, `business-analyst-agent`)

---

## 1. Product Vision & Problem Statement

### 1.1 Problem Statement
Developers, evaluators, and product teams building or demonstrating full-stack Indian e-commerce workflows frequently face two extremes: toy CRUD demos that lack realistic checkout, 2FA, GST invoicing, and concurrency safety, or heavyweight microservices that require complex cloud/DB/payment-sandbox setup before a single order can be placed.

### 1.2 Product Vision
**Amazon MVP** delivers a zero-setup, enterprise-architected, full-stack B2C e-commerce platform (Spring Boot + Angular + embedded H2) that feels like a real Indian online marketplaceâ€”combining fast multi-facet product discovery, persistent cart/wishlist continuity, a realistic multi-mode simulated payment gateway (Card/UPI/NetBanking/COD with OTP/Success/Fail outcomes), downloadable GST PDF invoices, order lifecycle tracking, and a lightweight admin console.

---

## 2. OKRs & North Star Metric

### 2.1 North Star Metric & Causal Driver Tree
- **North Star Metric (Lagging):** **Completed Verified Orders with GST Invoice Generated**
  - **Driver 1 (Discovery -> PDP):** Search-to-PDP Click-Through Rate (CTR >= 35%)
  - **Driver 2 (PDP -> Cart):** Add-to-Cart Conversion Rate (>= 18%)
  - **Driver 3 (Cart -> Checkout):** Cart-to-Order Completion Rate (>= 65%)
  - **Driver 4 (Checkout -> Paid):** Simulated Payment Success/Recovery Rate (>= 95% on valid attempts)

### 2.2 Product OKRs
| Objective | Key Result (Leading / Lagging) | Target |
|---|---|---|
| **O1: Deliver instant, accurate product discovery** | **KR1.1 (Leading):** p95 catalog search & filter API latency | `< 250 ms` |
| | **KR1.2 (Lagging):** Zero-result search rate on seeded catalog | `< 5%` |
| **O2: Ensure frictionless, atomic checkout** | **KR2.1 (Leading):** Guest-to-auth cart merge success rate | `100%` |
| | **KR2.2 (Lagging):** Oversell / negative-stock incidents under concurrent checkout | `0` |
| **O3: Guarantee production-grade quality & compliance** | **KR3.1 (Leading):** Automated Triad (Positive/Negative/Edge) test coverage | `>= 80%` |
| | **KR3.2 (Lagging):** Cold-start boot time with H2 zero-setup profile | `< 15 seconds` |

---

## 3. User Personas & Jobs-to-Be-Done (JTBD)

### Persona 1: Aarav Mehta â€” Value-Conscious Metro Shopper (`CUSTOMER`)
- **Demographics:** 28, Software Engineer in Bengaluru, shops via desktop & mobile web.
- **JTBD:** *"When I need electronics or home essentials quickly, I want to filter by rating and price, save items for later, pay via UPI/Card with clear OTP confirmation, and download a GST invoice for reimbursement."*
- **Pain Points:** Losing cart items after login; unclear delivery fees/GST breakup; inability to cancel before dispatch.

### Persona 2: Priya Nair â€” Occasional Guest-to-Registered Buyer (`GUEST` -> `CUSTOMER`)
- **Demographics:** 34, Marketing Manager in Mumbai, browses during commute and checks out later.
- **JTBD:** *"When I add products while browsing as a guest, I want my cart preserved automatically when I sign up and verify OTP, so I don't have to re-search everything."*
- **Pain Points:** Forced login before browsing; losing guest cart upon registration; slow page loads.

### Persona 3: Vikram Singh â€” Store Operations Admin (`ADMIN`)
- **Demographics:** 31, E-Commerce Operations Lead.
- **JTBD:** *"When stock runs low or new orders arrive, I want a clean dashboard to see which products need replenishment, add/update products, monitor KPIs, and advance supported order statuses (`CONFIRMED` -> `SHIPPED` -> `DELIVERED`) without touching a database console."*
- **Pain Points:** Manual SQL updates; accidental invalid order status jumps; lack of low-stock visibility.

---

## 4. Prioritization (Kano Model & WSJF Framing)

| Feature Group | Kano Classification | WSJF Priority | Target Phase |
|---|---|---|---|
| Auth, JWT & Simulated 2FA/OTP (`FR-001`..`FR-004`) | Must-be | P0 (Critical) | MVP Core |
| Catalog Search, Filter, Sort & PDP (`FR-005`..`FR-011`) | Must-be / One-dimensional | P0 (Critical) | MVP Core |
| Persistent Cart, Merge & Wishlist (`FR-012`..`FR-015`) | One-dimensional | P0 (Critical) | MVP Core |
| Saved Addresses & Atomic Checkout (`FR-016`..`FR-018`) | Must-be | P0 (Critical) | MVP Core |
| Simulated Payment Gateway + Outcomes (`FR-019`..`FR-020`) | Attractive / Differentiator | P0 (Critical) | MVP Core |
| GST PDF Invoice & Order Timeline (`FR-021`..`FR-023`) | Must-be / Attractive | P1 (High) | MVP Core |
| Lightweight Admin Dashboard (`FR-024`..`FR-025`) | One-dimensional | P1 (High) | MVP Core |

---

## 5. Functional Requirements (`FR-001` â€“ `FR-025`)

### 5.1 Authentication, Security & 2FA (`FR-001` â€“ `FR-004`)

#### `FR-001`: Customer Sign Up with DPDP Consent
- **Priority:** P0 | **Kano:** Must-be | **BRD Goal:** `BG-001`, `BG-008`
- **Description:** New users can register with full name, unique email, 10-digit Indian mobile number, password (min 8 chars, 1 uppercase, 1 digit, 1 special char), and explicit DPDP Act consent checkbox. Passwords are hashed using BCrypt (cost >= 10).
- **Acceptance Criteria (Gherkin):**
  - **Given** a guest on the Sign Up form enters valid details, a unique email, and checks the DPDP consent box, **When** they submit, **Then** the system creates a `CUSTOMER` account, records `dpdpConsentAt`, and initiates 2FA/OTP verification or returns an authenticated session.
  - **Given** an email that already exists (case-insensitive), **When** submitted, **Then** the system returns HTTP `409 Conflict` with error code `EMAIL_ALREADY_EXISTS`.

#### `FR-002`: User Login & JWT Token Issuance
- **Priority:** P0 | **Kano:** Must-be | **BRD Goal:** `BG-001`
- **Description:** Registered users authenticate with email and password. Upon credential validation (and 2FA completion if enabled), the backend issues a signed JWT access token containing `userId`, `email`, and `role` claims with configurable expiration (default 24h).
- **Acceptance Criteria (Gherkin):**
  - **Given** valid credentials, **When** the user submits login, **Then** the system verifies the BCrypt hash and either triggers the simulated 2FA OTP challenge (`FR-003`) or issues a signed JWT if 2FA is disabled.
  - **Given** invalid password or unknown email, **When** submitted, **Then** the system returns HTTP `401 Unauthorized` with a generic `INVALID_CREDENTIALS` message (no user enumeration).

#### `FR-003`: Simulated 2FA / OTP Verification
- **Priority:** P0 | **Kano:** Attractive | **BRD Goal:** `BG-001`
- **Description:** Users with 2FA enabled (default ON for demo clarity, toggleable in profile) receive a simulated 6-digit numeric OTP valid for 300 seconds. For zero-setup local evaluation, the simulated OTP is surfaced via a non-intrusive dev/demo notification banner or server log and validated via `/api/v1/auth/verify-2fa`. Maximum 3 failed attempts before OTP invalidation.
- **Acceptance Criteria (Gherkin):**
  - **Given** a pending 2FA challenge token and the matching 6-digit OTP within 300s, **When** submitted, **Then** the system issues the full JWT access token.
  - **Given** 3 consecutive incorrect OTP attempts or an expired OTP (> 300s), **When** submitted, **Then** the system rejects verification with HTTP `400`/`401` and requires requesting a new OTP.

#### `FR-004`: User Profile & Role-Based Access Control (RBAC)
- **Priority:** P0 | **Kano:** Must-be | **BRD Goal:** `BG-001`, `BG-006`
- **Description:** Authenticated users can view/update their profile (full name, phone, 2FA toggle) and log out. Endpoints enforce strict RBAC: `/api/v1/admin/**` requires `ADMIN` role; customer resources enforce ownership (`principal.id == resource.userId`).
- **Acceptance Criteria (Gherkin):**
  - **Given** a `CUSTOMER` JWT, **When** calling any `/api/v1/admin/**` endpoint, **Then** the system returns HTTP `403 Forbidden`.
  - **Given** an unauthenticated request to `/api/v1/orders`, **When** called, **Then** the system returns HTTP `401 Unauthorized`.

---

### 5.2 Catalog Search, Filter & Sort (`FR-005` â€“ `FR-008`)

#### `FR-005`: Paginated Product Catalog & Category Browsing
- **Priority:** P0 | **Kano:** Must-be | **BRD Goal:** `BG-002`
- **Description:** Users can browse active products in a responsive grid with pagination (`page`, `size`), category navigation (e.g., Electronics, Fashion, Home & Kitchen, Books, Appliances), and Prime/Fast-Delivery badges.
- **Acceptance Criteria (Gherkin):**
  - **Given** active seeded products in the catalog, **When** `GET /api/v1/products?page=0&size=12` is called, **Then** the system returns paginated product cards with `totalElements`, `totalPages`, and category metadata.

#### `FR-006`: Keyword Search with Debounced Auto-Suggest
- **Priority:** P0 | **Kano:** One-dimensional | **BRD Goal:** `BG-002`
- **Description:** The top navigation search bar supports keyword matching across product `title`, `brand`, `description`, and `category` (case-insensitive), plus a debounced (300ms) auto-suggest dropdown showing top 5 matching product titles/categories.
- **Acceptance Criteria (Gherkin):**
  - **Given** a user types `"wireless"` into the search bar, **When** 300ms elapses, **Then** auto-suggestions appear; submitting executes `GET /api/v1/products?q=wireless` and displays matching results.

#### `FR-007`: Multi-Faceted Catalog Filtering
- **Priority:** P0 | **Kano:** One-dimensional | **BRD Goal:** `BG-002`
- **Description:** Users can combine filters: `categoryId`, `minPrice`, `maxPrice`, `minRating` (e.g., 4â˜… & up), `brand`, and `inStockOnly` (boolean). Active filters appear as removable chips.
- **Acceptance Criteria (Gherkin):**
  - **Given** filters `category=Electronics`, `minPrice=1000`, `maxPrice=50000`, `minRating=4`, **When** applied, **Then** only active products satisfying all predicates simultaneously are returned.

#### `FR-008`: Catalog Sorting
- **Priority:** P1 | **Kano:** One-dimensional | **BRD Goal:** `BG-002`
- **Description:** Users can sort catalog results by: `RELEVANCE` (default), `PRICE_ASC`, `PRICE_DESC`, `RATING_DESC`, and `NEWEST`.
- **Acceptance Criteria (Gherkin):**
  - **Given** a filtered product list, **When** `sortBy=price_asc` is selected, **Then** returned items are ordered in non-decreasing order of `sellingPrice`.

---

### 5.3 Product Detail & Reviews (`FR-009` â€“ `FR-011`)

#### `FR-009`: Product Detail Page (PDP)
- **Priority:** P0 | **Kano:** Must-be | **BRD Goal:** `BG-002`
- **Description:** Displays product title, brand, SKU, image gallery with thumbnail switcher, MRP (strikethrough), `sellingPrice`, computed discount %, GST rate %, HSN code, stock status (`In Stock`, `Only X left!`, `Out of Stock`), specifications list, and Add-to-Cart / Buy-Now / Wishlist actions.
- **Acceptance Criteria (Gherkin):**
  - **Given** a valid product ID, **When** the user opens `/products/:id`, **Then** all pricing, stock, tax metadata, and action buttons render accurately; if `stockQuantity == 0`, Add-to-Cart is disabled.

#### `FR-010`: Ratings Summary & Paginated Customer Reviews
- **Priority:** P1 | **Kano:** One-dimensional | **BRD Goal:** `BG-002`
- **Description:** PDP displays average star rating (0.0â€“5.0), total review count, 5â˜…â€“1â˜… percentage distribution bars, and paginated customer reviews with "Verified Purchase" badges.
- **Acceptance Criteria (Gherkin):**
  - **Given** a product with 5 reviews, **When** the PDP loads, **Then** the rating histogram sums to 100% and reviews are listed newest-first.

#### `FR-011`: Submit Product Review & Rating
- **Priority:** P1 | **Kano:** One-dimensional | **BRD Goal:** `BG-002`
- **Description:** Authenticated customers can submit a 1â€“5 star rating, headline, and review body. One review per `(userId, productId)` is enforced; `verifiedPurchase` is auto-flagged `true` if the user has a `DELIVERED` or `PLACED` order containing that product. Product `averageRating` and `reviewCount` recalculate immediately.
- **Acceptance Criteria (Gherkin):**
  - **Given** an authenticated customer who has not yet reviewed product P, **When** they submit a 5-star review, **Then** the review is saved and product P's `averageRating` and `reviewCount` update immediately.
  - **Given** the same customer attempts a second review for product P, **When** submitted, **Then** the system returns HTTP `409 Conflict` (`REVIEW_ALREADY_EXISTS`).

---

### 5.4 Persistent Cart, Wishlist & Save-for-Later (`FR-012` â€“ `FR-015`)

#### `FR-012`: Persistent Shopping Cart CRUD
- **Priority:** P0 | **Kano:** Must-be | **BRD Goal:** `BG-003`
- **Description:** Authenticated users have a database-persisted cart supporting Add Item, Update Quantity (1 to `min(10, stockQuantity)`), Remove Item, and Clear Cart. Guest users maintain a localStorage cart.
- **Acceptance Criteria (Gherkin):**
  - **Given** an authenticated customer adds 2 units of an in-stock product, **When** they refresh the browser or log in from another tab, **Then** the cart retains the exact items and quantities.
  - **Given** a requested quantity exceeding available stock or the 20-unit per-line cap, **When** submitted, **Then** the API returns HTTP `400 Bad Request` (`INSUFFICIENT_STOCK` or `MAX_QUANTITY_EXCEEDED`).

#### `FR-013`: Guest-to-Authenticated Cart Merge
- **Priority:** P0 | **Kano:** Attractive | **BRD Goal:** `BG-003`
- **Description:** When a guest with items in `localStorage` logs in or signs up, the frontend calls `POST /api/v1/cart/merge` to merge guest items into the user's server cart (summing quantities up to `min(10, stockQuantity)`).
- **Acceptance Criteria (Gherkin):**
  - **Given** a guest cart with 1 unit of Product A and an existing server cart with 2 units of Product A, **When** the user logs in, **Then** the merged server cart contains 3 units of Product A (capped by available stock/20) and `localStorage` guest cart is cleared.

#### `FR-014`: Cart Pricing, GST & Delivery Fee Breakdown
- **Priority:** P0 | **Kano:** Must-be | **BRD Goal:** `BG-003`, `BG-005`
- **Description:** Cart summary dynamically computes: item-wise subtotal, total GST (inclusive/exclusive breakdown clearly displayed per item's `gstRatePercent`), delivery fee (`â‚¹0` if subtotal >= `â‚¹499`, else `â‚¹49`), and Grand Total.
- **Acceptance Criteria (Gherkin):**
  - **Given** cart subtotal is ₹450, **When** summary is computed, **Then** `deliveryFee` is ₹49; adding an item bringing subtotal to ₹520 updates `deliveryFee` to ₹0 (Free Delivery).

#### `FR-015`: Wishlist & Save-for-Later
- **Priority:** P1 | **Kano:** One-dimensional | **BRD Goal:** `BG-003`
- **Description:** Authenticated users can add/remove products to their Wishlist, move Cart items to "Save for Later", and move Saved/Wishlist items back to Cart.
- **Acceptance Criteria (Gherkin):**
  - **Given** an item in the Cart, **When** the customer clicks "Save for Later", **Then** the item is removed from active Cart totals and appears in the Saved for Later / Wishlist section.

---

### 5.5 Saved Delivery Addresses (`FR-016` â€“ `FR-017`)

#### `FR-016`: Saved Addresses CRUD (Indian Format)
- **Priority:** P0 | **Kano:** Must-be | **BRD Goal:** `BG-004`
- **Description:** Customers can create, view, edit, and delete delivery addresses containing: `recipientName`, `phone` (10 digits), `line1`, `line2` (optional), `landmark` (optional), `city`, `state`, and `pinCode` (6-digit Indian PIN `^[1-9][0-9]{5}$`).
- **Acceptance Criteria (Gherkin):**
  - **Given** a valid Indian address with PIN `560001`, **When** saved, **Then** it persists in the user's address book; an invalid 5-digit PIN is rejected with HTTP `400`.

#### `FR-017`: Default Address & Checkout Selection
- **Priority:** P0 | **Kano:** One-dimensional | **BRD Goal:** `BG-004`
- **Description:** Customers can mark one address as `isDefault = true` (automatically unsetting previous default). Checkout pre-selects the default address and allows switching or adding a new address inline.
- **Acceptance Criteria (Gherkin):**
  - **Given** a user with 2 saved addresses sets Address B as default, **When** they enter Checkout, **Then** Address B is pre-selected; placing an order snapshots Address B onto the order so later address edits do not mutate historical orders.

---

### 5.6 Checkout & Realistic Simulated Payment Gateway (`FR-018` â€“ `FR-020`)

#### `FR-018`: Atomic Order Checkout & Inventory Reservation
- **Priority:** P0 | **Kano:** Must-be | **BRD Goal:** `BG-004`
- **Description:** Checkout validates submitted order lines, address ownership, active products and available inventory (`stockQuantity - reservedQuantity`) inside one database transaction. It atomically reserves all line quantities for 15 minutes; failed payment, cancellation, or expiry releases the hold, while successful payment/COD consumes the hold and reduces physical stock exactly once.
- **Acceptance Criteria (Gherkin):**
  - **Given** a product with one available unit and two concurrent checkout requests, **When** both execute, **Then** exactly one reserves it and the other fails with HTTP `409 Conflict`; the winner's unpaid hold is visible as reserved stock until payment or expiry.

#### `FR-019`: Multi-Mode Realistic Simulated Payment Gateway
- **Priority:** P0 | **Kano:** Attractive | **BRD Goal:** `BG-004`
- **Description:** Checkout supports 4 realistic Indian payment modes:
  1. **Credit / Debit Card:** Card number (Luhn check), expiry (`MM/YY` future), CVV (3â€“4 digits), cardholder name. Only last 4 digits stored.
  2. **UPI:** UPI ID (`name@bank` regex) or simulated QR scan timer.
  3. **NetBanking:** Bank selector (SBI, HDFC, ICICI, Axis, Kotak).
  4. **Cash on Delivery (COD):** Available only when `grandTotal <= â‚¹50,000`.
- **Acceptance Criteria (Gherkin):**
  - **Given** a cart total of `â‚¹65,000`, **When** viewing payment options, **Then** COD is disabled with an explanatory message (`COD_LIMIT_EXCEEDED`), while Card, UPI, and NetBanking remain selectable.

#### `FR-020`: Simulated Payment OTP / Success / Failure Outcomes
- **Priority:** P0 | **Kano:** Attractive | **BRD Goal:** `BG-004`
- **Description:** For Card, UPI, and NetBanking, clicking "Pay Now" opens a realistic **Simulated Bank/UPI Gateway Modal** with:
  - 3DS / UPI PIN / Bank OTP input (simulated OTP e.g. `123456` or displayed demo OTP)
  - Explicit test-control outcome buttons/options: **Simulate Success**, **Simulate Insufficient Funds / Declined**, and **Simulate Gateway Timeout**.
  - On **Failure/Timeout**: Order transitions to `PAYMENT_FAILED`, reserved stock is restored, and user can retry payment without losing cart items.
  - On **Success** (or **COD**): Order is `CONFIRMED` (or `PLACED` for COD), cart is cleared, and GST invoice number is generated idempotently.
- **Acceptance Criteria (Gherkin):**
  - **Given** a pending payment in the Simulated Gateway Modal, **When** "Simulate Insufficient Funds" is triggered, **Then** payment status becomes `FAILED`, stock is restored, and an actionable Retry option is shown.
  - **Given** valid OTP and "Simulate Success", **When** confirmed, **Then** a unique `transactionRef` and `invoiceNumber` are recorded, cart is emptied, and the user is redirected to Order Confirmation.

---

### 5.7 GST PDF Invoice & Order History (`FR-021` â€“ `FR-023`)

#### `FR-021`: Downloadable GST Tax Invoice PDF
- **Priority:** P1 | **Kano:** Must-be | **BRD Goal:** `BG-005`
- **Description:** For every confirmed/placed order, the backend generates a downloadable PDF (`application/pdf`, `Content-Disposition: attachment`) containing: Seller Legal Name & GSTIN, Invoice Number & Date, Order Number, Buyer Name & Shipping Address, itemized table (Product, HSN, Qty, Taxable Value, CGST/SGST or IGST rate & amount, Line Total), Delivery Fee, and Grand Total in INR.
- **Acceptance Criteria (Gherkin):**
  - **Given** a confirmed order owned by Customer A, **When** Customer A requests `GET /api/v1/orders/{orderId}/invoice`, **Then** a valid, non-empty PDF binary (`%PDF-`) is returned with accurate GST calculations.
  - **Given** Customer B requests Customer A's invoice, **When** called, **Then** the system returns HTTP `403 Forbidden`.

#### `FR-022`: Order History & Order Detail View
- **Priority:** P0 | **Kano:** Must-be | **BRD Goal:** `BG-005`
- **Description:** Customers can view a paginated list of their orders sorted newest-first, showing order number, date, grand total, payment mode/status, current order status, item thumbnails, and link to Order Detail & Invoice download.
- **Acceptance Criteria (Gherkin):**
  - **Given** a customer with 3 past orders, **When** navigating to `/orders`, **Then** all 3 orders render newest-first with accurate totals and status badges.

#### `FR-023`: Order Status Timeline & Customer Cancellation
- **Priority:** P1 | **Kano:** One-dimensional | **BRD Goal:** `BG-005`
- **Description:** Order Detail displays a timestamped timeline for supported states (`PLACED`, `PAYMENT_PENDING`, `PAID`, `CONFIRMED`, `SHIPPED`, `DELIVERED`, or `CANCELLED`). `PACKED` and `OUT_FOR_DELIVERY` are future states pending backend transitions and fulfillment integrations. Customers can cancel an eligible order before shipment; cancellation atomically restores product stock and marks a successful simulated payment as `REFUND_INITIATED` (if prepaid).
- **Acceptance Criteria (Gherkin):**
  - **Given** an order in `CONFIRMED` state, **When** the customer clicks "Cancel Order" and confirms, **Then** status transitions to `CANCELLED`, product stock is incremented back, and timeline updates.
  - **Given** an order in `SHIPPED` or `DELIVERED` state, **When** cancellation is attempted, **Then** the button is hidden/disabled and the API returns HTTP `400 Bad Request` (`CANCELLATION_NOT_ALLOWED`).

---

### 5.8 Lightweight Admin Dashboard (`FR-024` â€“ `FR-025`)

#### `FR-024`: Admin Product & Inventory Management
- **Priority:** P1 | **Kano:** One-dimensional | **BRD Goal:** `BG-006`
- **Description:** `ADMIN` users can page through active and archived products, filter by active status, create products, edit product details (price, MRP, GST %, HSN, description, images), adjust `stockQuantity`, soft-deactivate discontinued products, and reactivate archived products.
- **Acceptance Criteria (Gherkin):**
  - **Given** an authenticated `ADMIN`, **When** creating a product via `POST /api/v1/admin/products` with valid SKU and price, **Then** it is persisted and immediately searchable in the customer catalog.

#### `FR-025`: Admin Order Fulfillment & KPI Summary
- **Priority:** P1 | **Kano:** One-dimensional | **BRD Goal:** `BG-006`
- **Description:** `ADMIN` users view captured online payment revenue, total orders, active products with stock below 5 units, registered customer count, and up to 10 low-stock product cards ordered by available stock, plus paginated customer orders/users. COD is tracked as collection pending, not captured revenue. The order table allows valid state-machine transitions.
- **Acceptance Criteria (Gherkin):**
  - **Given** an order in `CONFIRMED` status, **When** Admin advances status to `SHIPPED`, **Then** status and timeline timestamp update; attempting an unsupported transition (e.g., `CONFIRMED` -> `PACKED` or `PLACED` -> `DELIVERED`) returns HTTP `400 Bad Request` (`INVALID_STATUS_TRANSITION`).

---

## 6. Non-Functional Requirements (`NFR-001` â€“ `NFR-010`)

| NFR ID | Category `[FURPS+]` | Requirement & Measurable Target | Verification Method |
|---|---|---|---|
| **NFR-001** | Performance `[P]` | **API Latency:** Catalog search, filter, PDP, and cart endpoints respond in **< 250 ms (p95)**; checkout and PDF invoice generation respond in **< 500 ms (p95)** under 50 concurrent local users. | JUnit / MockMvc timing assertions & Actuator metrics |
| **NFR-002** | Performance `[P]` | **Frontend Web Vitals:** First Contentful Paint (FCP) **< 1.5s**, Largest Contentful Paint (LCP) **< 2.5s**, Cumulative Layout Shift (CLS) **< 0.1** on local production build. | Angular prod build + Lighthouse / DevTools check |
| **NFR-003** | Security `[+]` | **Authentication & OWASP Hardening:** Passwords hashed with BCrypt (cost >= 10); JWT signed with >= 256-bit secret; Bean Validation on all inputs; strict CORS whitelist; zero PII/secrets in logs. | Security unit/integration tests (`TC-004`, `TC-005`) |
| **NFR-004** | Compliance `[+]` | **DPDP Act 2023 Compliance:** Explicit unbundled consent captured at signup (`dpdpConsentAt`); card numbers/CVVs never persisted; strict resource ownership enforcement. | API contract & DB schema inspection |
| **NFR-005** | Portability `[S]` | **Zero-Setup Database Portability:** Default `dev` profile runs with embedded H2 (in-memory/file) and auto-seeds >= 20 products + demo Customer & Admin users with zero external DB installation; `prod` profile supports PostgreSQL/MySQL via env vars. | Fresh `mvn spring-boot:run` boot test (< 15s) |
| **NFR-006** | Reliability `[R]` | **Transactional Atomicity & Idempotency:** Checkout and stock updates execute in `@Transactional` boundaries with optimistic/pessimistic locking (`@Version` or atomic conditional update) preventing negative stock; payment confirmation is idempotent. | Concurrent checkout integration test |
| **NFR-007** | Supportability `[S]` | **Testability & Triad Coverage:** Backend and Frontend maintain **>= 80% line coverage** with Triad tests (Positive, Negative, Edge-Case) and OpenAPI 3.0 Swagger UI enabled. | `mvn test` + JaCoCo + `ng test` |
| **NFR-008** | Usability `[U]` | **Accessibility & Responsive UX:** WCAG 2.1 AA / RPwD Act 2016 Â§40 compliance: keyboard-navigable controls, ARIA labels, >= 4.5:1 contrast, responsive layouts for Mobile (375px), Tablet (768px), Desktop (1280px+). | Accessibility audit & responsive viewport check |
| **NFR-009** | Supportability `[S]` | **Observability & Auditing:** Spring Actuator `/actuator/health` exposed; JPA auditing (`createdAt`, `updatedAt`) on core entities; structured SLF4J logging with request correlation IDs. | Actuator & log inspection |
| **NFR-010** | Maintainability `[S]` | **Code Quality & Standards:** Strict adherence to Javadoc/TSDoc Level 2.2 docstrings-only (no inline narration comments), DTO/Form separation (`15-dto-form-separation`), and unified `ApiResponse<T>` wrapper (`17-api-response-wrapper`). | Static review / Checkstyle / ESLint |

---

## 7. Non-Goals & Open Questions

### 7.1 Non-Goals
- Multi-seller marketplace onboarding, commission splits, or seller payouts.
- Real SMS/Email SMTP gateway integration (simulated in-app OTP & dev logs suffice).
- Real-time WebSocket chat or live GPS delivery tracking.

### 7.2 Open Questions
1. **Intra-State vs Inter-State GST Default:** Assume Seller state = Karnataka (`KA`); if shipping address state == `Karnataka`, split GST into `CGST (50%) + SGST (50%)`, else `IGST (100%)`. *(Recommended default for HLD)*
2. **Demo Credentials:** Seed `customer@amazonmvp.in` (`Customer@123`) and `admin@amazonmvp.in` (`Admin@123`) on startup for one-click evaluator login.

---

## 8. Requirements Traceability Matrix (RTM)

**Coverage Summary:**
- Total Requirements: **35** (`FR-001`..`FR-025`, `NFR-001`..`NFR-010`)
- Covered Requirements: **35 / 35** (**Coverage Ratio CR = 1.00**, **0 Orphan Requirements**)

| BRD Goal | Req ID | Requirement Summary | API Endpoint(s) / System Component | Test Case ID(s) | Status |
|---|---|---|---|---|---|
| `BG-001` | `FR-001` | Customer Sign Up & DPDP Consent | `POST /api/v1/auth/signup` | `TC-001`, `TC-002` | Covered |
| `BG-001` | `FR-002` | User Login & JWT Issuance | `POST /api/v1/auth/login` | `TC-003`, `TC-004` | Covered |
| `BG-001` | `FR-003` | Simulated 2FA / OTP Verification | `POST /api/v1/auth/verify-2fa`, `POST /api/v1/auth/resend-2fa` | `TC-005`, `TC-006` | Covered |
| `BG-001` | `FR-004` | Profile & RBAC Guards | `GET/PUT /api/v1/users/me`, `/api/v1/admin/**` | `TC-007` | Covered |
| `BG-002` | `FR-005` | Paginated Catalog & Categories | `GET /api/v1/products`, `GET /api/v1/products/categories` | `TC-008` | Covered |
| `BG-002` | `FR-006` | Keyword Search & Auto-Suggest | `GET /api/v1/products?q=`, `GET /api/v1/products/suggest` | `TC-009` | Covered |
| `BG-002` | `FR-007` | Multi-Faceted Filtering | `GET /api/v1/products?categoryId=&minPrice=&maxPrice=&minRating=` | `TC-010` | Covered |
| `BG-002` | `FR-008` | Catalog Sorting | `GET /api/v1/products?sortBy=` | `TC-011` | Covered |
| `BG-002` | `FR-009` | Product Detail Page (PDP) | `GET /api/v1/products/{id}` | `TC-012` | Covered |
| `BG-002` | `FR-010` | Ratings Summary & Reviews List | `GET /api/v1/products/{id}/reviews` | `TC-013` | Covered |
| `BG-002` | `FR-011` | Submit Product Review | `POST /api/v1/products/{id}/reviews` | `TC-014`, `TC-015` | Covered |
| `BG-003` | `FR-012` | Persistent Shopping Cart CRUD | `GET/POST/PUT/DELETE /api/v1/cart/**` | `TC-016`, `TC-017` | Covered |
| `BG-003` | `FR-013` | Guest-to-Auth Cart Merge | `POST /api/v1/cart/merge` | `TC-018` | Covered |
| `BG-003` | `FR-014` | Cart Pricing, GST & Delivery Fee | `GET /api/v1/cart` (Summary DTO) | `TC-019` | Covered |
| `BG-003` | `FR-015` | Wishlist & Save-for-Later | `GET/POST/DELETE /api/v1/wishlist/**`, `POST /api/v1/cart/save-for-later/{itemId}` | `TC-020` | Covered |
| `BG-004` | `FR-016` | Saved Addresses CRUD | `GET/POST/PUT/DELETE /api/v1/addresses/**` | `TC-021` | Covered |
| `BG-004` | `FR-017` | Default Address Selection | `PATCH /api/v1/addresses/{id}/default` | `TC-022` | Covered |
| `BG-004` | `FR-018` | Atomic Checkout & Stock Lock | `POST /api/v1/orders` | `TC-023`, `TC-024` | Covered |
| `BG-004` | `FR-019` | Multi-Mode Payment Gateway | `POST /api/v1/payments/initiate` | `TC-025` | Covered |
| `BG-004` | `FR-020` | Simulated OTP / Success / Fail | `POST /api/v1/payments/confirm` | `TC-026`, `TC-027` | Covered |
| `BG-005` | `FR-021` | Downloadable GST PDF Invoice | `GET /api/v1/invoices/{orderId} (metadata), GET /api/v1/invoices/{orderId}/pdf (PDF)` | `TC-028` | Covered |
| `BG-005` | `FR-022` | Order History & Detail View | `GET /api/v1/orders`, `GET /api/v1/orders/{id}` | `TC-029` | Covered |
| `BG-005` | `FR-023` | Order Timeline & Cancellation | `POST /api/v1/orders/{id}/cancel` | `TC-030`, `TC-031` | Covered |
| `BG-006` | `FR-024` | Admin Product & Stock CRUD | `POST/PUT/DELETE /api/v1/admin/products/**` | `TC-032` | Covered |
| `BG-006` | `FR-025` | Admin Order Transitions & KPIs | `GET /api/v1/admin/dashboard`, `PATCH /api/v1/admin/orders/{id}/status` | `TC-033`, `TC-034` | Covered |
| `BG-002` | `NFR-001` | API Latency (< 250ms / < 500ms) | Spring Boot Controllers & DB Indexes | `TC-035` | Covered |
| `BG-002` | `NFR-002` | Frontend Core Web Vitals | Angular Production Bundle | `TC-035` | Covered |
| `BG-001` | `NFR-003` | JWT, BCrypt & OWASP Security | Spring Security Filter Chain | `TC-004`, `TC-007` | Covered |
| `BG-008` | `NFR-004` | DPDP Act 2023 Compliance | Auth Consent & Entity Design | `TC-001`, `TC-025` | Covered |
| `BG-007` | `NFR-005` | Zero-Setup H2 Portability | `application.yml` + Data Seeder | `TC-008` | Covered |
| `BG-004` | `NFR-006` | Transactional Atomicity & Lock | `OrderService` + `@Transactional` | `TC-024` | Covered |
| `BG-008` | `NFR-007` | >= 80% Triad Test Coverage | JUnit 5 / Mockito + Jasmine/Karma | `TC-001`..`TC-035` | Covered |
| `BG-008` | `NFR-008` | WCAG 2.1 AA & Responsive UX | Angular Templates & Design Tokens | `TC-035` | Covered |
| `BG-007` | `NFR-009` | Observability & JPA Auditing | Actuator + `BaseAuditableEntity` | `TC-035` | Covered |
| `BG-008` | `NFR-010` | Level 2.2 Docstrings & DTO Rules | Checkstyle / Code Review Gate | `TC-035` | Covered |

