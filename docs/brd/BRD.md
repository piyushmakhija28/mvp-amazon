# Business Requirements Document (BRD) — Amazon MVP E-Commerce Platform

**Document ID:** `BRD-AMZN-MVP-001`  
**Version:** `1.0.0`  
**Status:** `Approved for Architecture & Design`  
**Standard Alignment:** ISO/IEC/IEEE 29148:2018, FURPS+ Taxonomy, India DPDP Act 2023, RPwD Act 2016  
**Authors:** Business Analysis & Product Management Practice (`business-analyst-agent`, `product-manager-agent`)

---

## 1. Introduction

### 1.1 Business Purpose
The **Amazon MVP** project establishes a full-featured, production-grade B2C e-commerce web platform tailored for the Indian retail market. Its primary business purpose is to deliver an end-to-end online shopping experience—from product discovery and personalized cart/wishlist management to realistic multi-mode simulated payments, GST-compliant PDF invoicing, order lifecycle tracking, and lightweight administrative operations—while maintaining zero-setup local portability and enterprise-grade architectural rigor.

### 1.2 Business Scope
**In-Scope Capabilities:**
- Customer onboarding, JWT-based authentication, and simulated 2FA/OTP verification.
- Multi-category product catalog with keyword search, faceted filtering, and sorting.
- Rich product detail pages with verified customer ratings and reviews.
- Persistent server-side shopping cart with guest-to-user merge, wishlist, and save-for-later.
- Indian-format saved delivery addresses (6-digit PIN code, State/City validation).
- Atomic checkout with a realistic simulated payment gateway (Card, UPI, NetBanking, COD) supporting OTP challenge, success, and failure/retry flows.
- Server-generated, downloadable GST Tax Invoice PDF (CGST/SGST/IGST breakdown, HSN codes).
- Customer order history, 5-stage visual status timeline, and pre-shipment cancellation.
- Lightweight Admin Dashboard for catalog CRUD, inventory updates, order fulfillment transitions, and operational KPIs.

**Out-of-Scope (MVP Boundaries):**
- Live third-party payment gateway integration (Razorpay/Stripe/PayU production keys).
- Multi-vendor seller onboarding portal and marketplace settlement payouts.
- Real-time logistics carrier webhook integration (Delhivery/BlueDart live tracking).
- Native iOS/Android mobile apps (responsive web application covers mobile viewports).

### 1.3 Business Overview & CATWOE Analysis
| Dimension | Definition |
|---|---|
| **C — Customers** | Online retail shoppers in India seeking fast discovery, transparent GST pricing, and reliable checkout; Platform Administrators managing catalog and orders. |
| **A — Actors** | Registered Customers, Guest Browsers, Store Administrators, Automated System Services (Auth, Inventory, Payment Simulator, PDF Invoice Engine). |
| **T — Transformation** | Unstructured shopping intent -> Authenticated, inventory-verified, tax-compliant, fulfilled e-commerce orders with downloadable GST invoices. |
| **W — Weltanschauung** | A clean, responsive, transparent, and trustworthy e-commerce MVP that demonstrates production engineering without external infrastructure friction. |
| **O — Owner** | Product & Engineering Leadership (`techdeveloper-org`). |
| **E — Environment** | Indian e-commerce & GST tax rules, DPDP Act 2023 privacy obligations, RPwD Act 2016 accessibility, zero-setup H2 database portability. |

### 1.4 Definitions and Acronyms
| Term | Definition |
|---|---|
| **BRD / PRD** | Business Requirements Document / Product Requirements Document |
| **CGST / SGST / IGST** | Central / State / Integrated Goods and Services Tax |
| **COD** | Cash on Delivery |
| **DPDP Act** | Digital Personal Data Protection Act, 2023 (India) |
| **FURPS+** | Functionality, Usability, Reliability, Performance, Supportability, + Constraints |
| **GSTIN** | Goods and Services Tax Identification Number (15-character Indian tax ID) |
| **HSN** | Harmonized System of Nomenclature (product tax classification code) |
| **JWT** | JSON Web Token |
| **OTP** | One-Time Password |
| **PDP** | Product Detail Page |
| **RTM** | Requirements Traceability Matrix |

---

## 2. Business Goals & Objectives

| Goal ID | Business Goal | Measurable Success Target |
|---|---|---|
| **BG-001** | Frictionless & Secure Customer Onboarding | Complete signup + JWT login + simulated 2FA/OTP in <= 45 seconds; 100% password hashing via BCrypt. |
| **BG-002** | High-Precision Product Discovery | Catalog search, multi-facet filter, and sort return accurate results in < 250 ms (p95). |
| **BG-003** | Zero-Loss Cart & Wishlist Continuity | 100% persistence of cart/wishlist across sessions; automatic guest cart merge on login. |
| **BG-004** | Realistic, Deterministic Checkout & Payment Simulation | Support 4 payment modes (Card, UPI, NetBanking, COD) with explicit Success/Fail/OTP simulation and zero overselling. |
| **BG-005** | Statutory GST Invoice & Order Transparency | 100% of confirmed orders generate a downloadable GST PDF invoice and a real-time 5-stage status timeline. |
| **BG-006** | Self-Service Store Administration | Admins can create/edit products, adjust stock, and advance order states with live KPI visibility. |
| **BG-007** | Zero-Setup Portability & Maintainability | Application boots out-of-the-box with embedded H2 database and seeded demo catalog in < 15 seconds. |
| **BG-008** | Regulatory & Quality Compliance | Full adherence to DPDP Act 2023 consent/minimization, WCAG 2.1 AA / RPwD Act 2016, and >= 80% automated test coverage. |

---

## 3. Stakeholder Analysis & RACI Matrix

### 3.1 User Classes and Characteristics
1. **Guest Shopper:** Unauthenticated visitor browsing catalog, searching/filtering products, viewing reviews, and adding items to a local browser cart.
2. **Registered Customer (`CUSTOMER`):** Authenticated shopper with saved addresses, persistent cart/wishlist, review submission rights, checkout/payment capability, GST invoice downloads, and order tracking.
3. **Store Administrator (`ADMIN`):** Privileged operator managing product catalog, inventory levels, order fulfillment status transitions, and store KPIs.

### 3.2 RACI Matrix
| Activity / Deliverable | Product Owner | Business Analyst | Solution Architect | Backend & Frontend Eng | QA Engineer | Store Admin |
|---|---|---|---|---|---|---|
| Business Goals & Scope Sign-off | **A / R** | **C** | **I** | **I** | **I** | **C** |
| BRD & RTM Authoring | **A** | **R** | **C** | **I** | **C** | **I** |
| HLD & OpenAPI Contract | **I** | **C** | **A / R** | **C** | **I** | **I** |
| Backend & Frontend Implementation | **I** | **C** | **A** | **R** | **C** | **I** |
| Triad Testing & UAT Sign-off | **A** | **C** | **I** | **C** | **R** | **C** |
| Catalog & Order Operations | **I** | **I** | **I** | **I** | **I** | **A / R** |

*(R = Responsible, A = Accountable, C = Consulted, I = Informed)*

---

## 4. Business Requirements (FURPS+ Categorized)

### 4.1 High-Level Functional Capability Areas `[FURPS: F]`
Detailed, testable specifications for `FR-001` through `FR-025` are defined in `docs/prd/PRD.md`. At the business level, capabilities map to 8 functional pillars:
1. **Identity, Access & 2FA (`FR-001` – `FR-004`):** Registration with DPDP consent, JWT authentication, simulated 6-digit OTP 2FA, and role-based access control.
2. **Catalog Discovery (`FR-005` – `FR-008`):** Paginated browsing, keyword search with suggestions, multi-facet filtering (category, price, rating, stock), and sorting.
3. **Product Details & Social Proof (`FR-009` – `FR-011`):** Rich PDP with MRP/discount/GST metadata, rating histogram, and verified-customer review submission.
4. **Cart & Wishlist Continuity (`FR-012` – `FR-015`):** Persistent cart CRUD, guest-to-user cart merge, GST/delivery fee calculation, wishlist, and save-for-later.
5. **Address Book (`FR-016` – `FR-017`):** Indian-format delivery address CRUD with PIN validation and default address selection.
6. **Checkout & Payment Simulation (`FR-018` – `FR-020`):** Atomic inventory reservation, 4-mode payment gateway (Card, UPI, NetBanking, COD), and simulated OTP/Success/Failure outcomes.
7. **Invoicing & Post-Purchase (`FR-021` – `FR-023`):** Downloadable GST PDF tax invoice, order history, 5-stage status timeline, and pre-shipment cancellation.
8. **Admin Operations (`FR-024` – `FR-025`):** Product/stock CRUD, order state transitions, and lightweight store KPI dashboard.

### 4.2 Business Rules (`BR-001` – `BR-010`)
| Rule ID | Business Rule Statement | Linked FRs |
|---|---|---|
| **BR-001** | Email addresses must be unique (case-insensitive) across all user accounts. | FR-001 |
| **BR-002** | Simulated 2FA OTPs are valid for 5 minutes (300 seconds) and allow a maximum of 3 verification attempts before requiring regeneration. | FR-003 |
| **BR-003** | Free standard delivery applies to orders with subtotal >= ₹499; orders below ₹499 incur a flat ₹49 delivery fee. | FR-014, FR-018 |
| **BR-004** | A customer may submit at most one review per product; submitting a new review requires authentication. | FR-011 |
| **BR-005** | Cart item quantity cannot exceed available product stock or a per-item maximum cap of 20 units per order. | FR-012, FR-018 |
| **BR-006** | Checkout must reserve inventory atomically; successful settlement consumes the reservation, while failed or cancelled orders release it exactly once. | FR-018, FR-020, FR-023 |
| **BR-007** | Cash on Delivery (COD) is available only for orders with grand total <= ₹50,000. | FR-019 |
| **BR-008** | GST Tax Invoice PDFs must display Seller GSTIN, Invoice Number, HSN code per line item, and tax split (CGST + SGST for intra-state, IGST for inter-state). | FR-021 |
| **BR-009** | Customers may cancel an order before shipment while it is in a supported cancellable status; shipped, delivered, and already cancelled orders cannot be cancelled. | FR-023 |
| **BR-010** | Supported order transitions are `PLACED` -> `PAYMENT_PENDING` -> `PAID` -> `CONFIRMED` -> `SHIPPED` -> `DELIVERED`, with cancellation allowed before shipment according to the backend transition matrix. `PACKED` and `OUT_FOR_DELIVERY` are future states until their backend transitions and fulfillment integrations are implemented. | FR-020, FR-023, FR-025 |

### 4.3 Data Requirements (`DR-001` – `DR-006`)
| Data ID | Entity / Domain | Core Attributes & Integrity Constraints |
|---|---|---|
| **DR-001** | `User` | `id`, `fullName`, `email` (unique), `passwordHash` (BCrypt), `phone`, `role` (`CUSTOMER`/`ADMIN`), `twoFactorEnabled`, `dpdpConsentAt`, `createdAt`, `updatedAt`. |
| **DR-002** | `Product` & `Category` | `id`, `sku` (unique), `title`, `description`, `brand`, `categoryId`, `mrp`, `sellingPrice`, `gstRatePercent`, `hsnCode`, `stockQuantity` (>= 0), `averageRating`, `reviewCount`, `active`, `imageUrls`. |
| **DR-003** | `CartItem` & `WishlistItem` | `id`, `userId`, `productId`, `quantity` (1..20), `savedForLater` (boolean), `addedAt`. Unique constraint on `(userId, productId, savedForLater)`. |
| **DR-004** | `Address` | `id`, `userId`, `recipientName`, `phone`, `line1`, `line2`, `city`, `state`, `pinCode` (6 digits), `isDefault`. |
| **DR-005** | `Order` & `OrderItem` | `orderNumber` (unique), `userId`, `shippingAddressSnapshot` (immutable JSON/fields), `subtotal`, `taxAmount`, `deliveryFee`, `grandTotal`, `paymentMethod`, `paymentStatus`, `orderStatus`, `invoiceNumber`, `items[]`. |
| **DR-006** | `PaymentTransaction` & `Review` | Payment: `transactionRef`, `orderId`, `mode`, `status`, `simulatedOutcome`, `timestamp`. Review: `userId`, `productId`, `rating` (1..5), `title`, `comment`, `verifiedPurchase`. |

### 4.4 Non-Functional Business Summary `[FURPS: U, R, P, S, +]`
Measured SLA targets for `NFR-001` through `NFR-010` are specified in `docs/prd/PRD.md`, covering API latency (< 250 ms p95), Core Web Vitals (LCP < 2.5s), JWT/BCrypt security, DPDP Act 2023 compliance, H2 zero-setup portability, transactional concurrency safety, >= 80% Triad test coverage, WCAG 2.1 AA accessibility, structured observability, and Level 2.2 docstring standards.

---

## 5. Constraints, Assumptions & Regulatory Compliance

### 5.1 DPDP Act 2023 Compliance (§3, §4, §8)
- **Lawful Purpose & Consent (§4):** Registration (`FR-001`) must present an explicit, unbundled consent notice explaining that name, email, phone, and address are collected solely for order fulfillment and GST invoicing.
- **Data Minimization (§3):** Only fields required for e-commerce fulfillment and statutory GST invoicing are collected. Payment card numbers/CVVs are validated transiently in the simulator and **never** persisted in the database (only masked last-4 digits and transaction reference are stored).
- **Security Safeguards (§8):** Passwords hashed with BCrypt, JWT signed secrets, PII masked in application logs, and strict user-ownership checks on all `/orders`, `/addresses`, `/cart`, and `/invoices` endpoints.

### 5.2 Accessibility Compliance (RPwD Act 2016 §40 / WCAG 2.1 AA)
- All interactive controls (search bar, filters, cart controls, payment modal, order timeline) must support keyboard navigation (`Tab`, `Enter`, `Escape`), visible focus indicators, semantic ARIA labels, and >= 4.5:1 text contrast ratio.

### 5.3 Assumptions & Dependencies
- **Zero-Setup Runtime:** Local development and evaluation run with embedded H2 database and pre-seeded sample products (minimum 20 products across 5 categories) + demo Customer and Admin accounts.
- **Simulated External Services:** OTP delivery and payment gateway responses are simulated deterministically in-app without requiring paid SMS or payment gateway merchant accounts.

---

## 6. Stakeholder Sign-Off

| Role | Name / Agent | Sign-Off Status | Date |
|---|---|---|---|
| Business Analyst | `business-analyst-agent` | Approved | 2026-12-09 |
| Product Manager | `product-manager-agent` | Approved | 2026-12-09 |
| Solution Architect | `solution-architect-agent` | Pending HLD Review | — |
