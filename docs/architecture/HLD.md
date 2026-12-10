# High-Level Design (HLD) â€” Amazon MVP E-Commerce Platform

> **Version:** 1.0.0 | **Status:** Current implementation reference | **Last Updated:** 2026-12-10
> **Compliance:** `15-dto-form-separation.md`, `17-api-response-wrapper.md`, `26-openapi-documentation.md`, `05-security-standards.md`, `46-architecture-documentation.md`

---

## 1. Executive Summary & System Goals

The **Amazon MVP** platform is a full-stack e-commerce web application built on **Spring Boot 4.1+ (Java 25)** and **Angular 20.3+**. It provides end-to-end shopping workflows including account registration with simulated 2FA/OTP, catalog browsing with search/filter/sort, product reviews, persistent shopping cart, wishlist/save-for-later, address book management, checkout with a realistic simulated payment gateway, downloadable GST-compliant PDF invoices, order tracking timelines, and a lightweight admin dashboard.

### Key Architectural Principles
- **Clean Layered Architecture:** Strict separation between Controllers (`@RestController`), Services (`@Service` with `@Transactional` boundaries), Repositories (`JpaRepository`), and Domain Entities.
- **Strict DTO / Form Separation (`15-dto-form-separation.md`):** Inbound payloads use `*CreateForm` / `*UpdateForm` / `*Form` classes with `@JsonIgnoreProperties(ignoreUnknown = true)` and validation sequence groups. Outbound payloads use immutable `*Dto` / `*SummaryDto` classes (`@Builder`, `@Getter`, `@JsonInclude(NON_NULL)`).
- **Unified API Envelope (`17-api-response-wrapper.md`):** Every REST endpoint returns `ResponseEntity<ApiResponseDto<T>>` (or `ApiResponseDto<Void>` for void/error responses) with `data`, `message`, `success`, `status`, and `timestamp`.
- **Zero-Setup Portability (`ADR-001`):** H2 in PostgreSQL compatibility mode with Flyway migrations for local development and automated tests; seamless switch to PostgreSQL 16+ in production.

---

## 2. C4 Architecture Views

### 2.1 Level 1 â€” System Context Diagram

```mermaid
flowchart LR
    Customer["Customer<br/>(Browser / SPA)"]
    Admin["Store Admin<br/>(Browser / SPA)"]
    Platform["Amazon MVP Platform<br/>(Angular 20.3 + Spring Boot 4.1)"]
    SimPay["Simulated Payment Gateway<br/>(Internal Module: Card/UPI/NB/COD)"]
    SimOtp["Simulated 2FA / OTP Service<br/>(Internal Module: Email/SMS Stub)"]
    PdfGen["OpenPDF Invoice Engine<br/>(GST PDF Generator)"]
    DB[("H2 PostgreSQL-Mode (Dev)<br/>PostgreSQL 16+ (Prod)")]

    Customer -->|"HTTPS / REST (JSON + JWT)"| Platform
    Admin -->|"HTTPS / REST (JSON + JWT + RBAC)"| Platform
    Platform --> SimPay
    Platform --> SimOtp
    Platform --> PdfGen
    Platform -->|"JDBC / JPA + Flyway"| DB
```

### 2.2 Level 2 â€” Container Diagram

```mermaid
flowchart TB
    subgraph ClientTier["Client Tier"]
        SPA["Angular 20.3 SPA<br/>(Signals, Standalone Components,<br/>HTTP Interceptors, Auth Guard)"]
    end

    subgraph ApiTier["Application Tier (Spring Boot 4.1+ / Java 25)"]
        Security["Spring Security Filter Chain<br/>(JWT Filter, RBAC, CORS, Rate Limiter)"]
        Controllers["REST Controllers<br/>(/api/v1/** returning ApiResponseDto&lt;T&gt;)"]
        Services["Service Layer<br/>(@Transactional Business Logic)"]
        SimModules["Internal Simulators<br/>(2FA OTP, Payment Gateway, OpenPDF)"]
        Repos["Spring Data JPA Repositories"]
        ExceptionHandler["GlobalExceptionHandler<br/>(@RestControllerAdvice -> ApiResponseDto&lt;Void&gt;)"]
    end

    subgraph DataTier["Data Tier"]
        Flyway["Flyway Migration Engine<br/>(V1__schema.sql, V2__seed_products.sql)"]
        RDBMS[("Relational Database<br/>H2 (Dev/Test) / PostgreSQL (Prod)")]
    end

    SPA -->|"HTTPS /api/v1/**<br/>Bearer JWT"| Security
    Security --> Controllers
    Controllers --> Services
    Controllers -.->|"Throws Domain Exceptions"| ExceptionHandler
    Services --> SimModules
    Services --> Repos
    Repos --> RDBMS
    Flyway -->|"Versioned DDL & Seed"| RDBMS
```

### 2.3 Level 3 â€” Backend Component Architecture

```mermaid
flowchart LR
    subgraph WebLayer["Web Layer (controller/ & form/)"]
        AuthCtrl["AuthController"]
        ProdCtrl["ProductController & ReviewController"]
        CartCtrl["CartController & WishlistController"]
        AddrCtrl["AddressController"]
        OrderCtrl["OrderController & InvoiceController"]
        PayCtrl["PaymentController"]
        AdminCtrl["AdminController"]
    end

    subgraph ServiceLayer["Service Layer (service/ & dto/)"]
        AuthSvc["AuthService + OtpService"]
        ProdSvc["ProductService + ReviewService"]
        CartSvc["CartService + WishlistService"]
        AddrSvc["AddressService"]
        OrderSvc["OrderService + InvoicePdfService"]
        PaySvc["SimulatedPaymentService"]
        AdminSvc["AdminDashboardService"]
    end

    subgraph PersistenceLayer["Persistence Layer (repository/ & entity/)"]
        UserRepo["UserRepository / OtpTokenRepository"]
        ProdRepo["ProductRepository / CategoryRepository / ReviewRepository"]
        CartRepo["CartRepository / WishlistRepository"]
        AddrRepo["AddressRepository"]
        OrderRepo["OrderRepository / OrderItemRepository / InvoiceRepository"]
        PayRepo["PaymentTransactionRepository"]
    end

    AuthCtrl --> AuthSvc --> UserRepo
    ProdCtrl --> ProdSvc --> ProdRepo
    CartCtrl --> CartSvc --> CartRepo
    AddrCtrl --> AddrSvc --> AddrRepo
    OrderCtrl --> OrderSvc --> OrderRepo
    PayCtrl --> PaySvc --> PayRepo
    AdminCtrl --> AdminSvc
    AdminSvc --> ProdRepo
    AdminSvc --> OrderRepo
    AdminSvc --> UserRepo
```

---

## 3. Core Domain Data Flows

### 3.1 Authentication & Simulated 2FA/OTP Flow

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant SPA as Angular SPA
    participant Auth as AuthController / AuthService
    participant DB as Database (users, otp_tokens)

    User->>SPA: Submit Email + Password (LoginForm)
    SPA->>Auth: POST /api/v1/auth/login
    Auth->>DB: Verify BCrypt password hash
    alt 2FA Enabled (Default for MVP)
        Auth->>DB: Generate 6-digit OTP (5m TTL), store hash
        Auth-->>SPA: 200 ApiResponseDto<AuthChallengeDto> (requires2fa=true, challengeId, devOtpHint)
        User->>SPA: Enter 6-digit OTP (VerifyOtpForm)
        SPA->>Auth: POST /api/v1/auth/verify-2fa
        Auth->>DB: Validate OTP & increment/clear attempts
        Auth-->>SPA: 200 ApiResponseDto<AuthTokenDto> (accessToken, refreshToken, UserDto)
    else 2FA Disabled
        Auth-->>SPA: 200 ApiResponseDto<AuthTokenDto>
    end
```

### 3.2 Checkout, Simulated Payment & GST Invoice Flow

```mermaid
sequenceDiagram
    autonumber
    actor Customer
    participant SPA as Angular SPA
    participant Order as OrderService
    participant Pay as SimulatedPaymentService
    participant Inv as InvoicePdfService
    participant DB as Database

    Customer->>SPA: Select Address & Review Cart
    SPA->>Order: POST /api/v1/orders (OrderCreateForm)
    Order->>DB: Validate current stock, snapshot order lines, create Order (PAYMENT_PENDING)
    Order-->>SPA: 201 ApiResponseDto<OrderDto>

    Customer->>SPA: Choose Payment Method (CARD/UPI/NET_BANKING/COD)
    SPA->>Pay: POST /api/v1/payments/initiate (PaymentInitiateForm + Idempotency-Key)
    Pay->>DB: Create PaymentTransaction (INITIATED / OTP_REQUIRED)
    Pay-->>SPA: 201 ApiResponseDto<PaymentDto>

    alt Method != COD
        Customer->>SPA: Enter Simulated 3DS/UPI OTP (or select outcome)
        SPA->>Pay: POST /api/v1/payments/confirm (PaymentConfirmForm)
        Pay->>DB: Update PaymentTransaction -> SUCCEEDED (or FAILED)
        Pay->>Order: Transition Order -> CONFIRMED, clear Cart, generate Invoice record
    else Method == COD
        Pay->>DB: Mark PaymentTransaction -> SUCCEEDED and Order -> CONFIRMED (COD)
        Pay->>Order: Transition Order -> CONFIRMED, clear Cart, generate Invoice record
    end

    Customer->>SPA: Click "Download GST Invoice"
    SPA->>Inv: GET /api/v1/invoices/{orderId}/pdf
    Inv-->>SPA: 200 application/pdf (Binary Stream with CGST/SGST breakdown)
```

---

## 4. Security Architecture (`05-security-standards.md`)

| Control | Implementation Strategy |
| :--- | :--- |
| **Authentication** | Stateless JWT (`Authorization: Bearer <token>`). Access Token TTL: 15 min; Refresh Token TTL: 7 days (stored hashed in DB for revocation). |
| **Password Hashing** | `BCryptPasswordEncoder` (strength 12). Plaintext passwords never logged or persisted. |
| **2FA / OTP** | 6-digit numeric OTP with 5-minute TTL and max 5 verification attempts per challenge (`ADR-002`). |
| **Authorization (RBAC)** | Role claims (`ROLE_CUSTOMER`, `ROLE_ADMIN`) enforced via `@PreAuthorize("hasRole('ADMIN')")` on `/api/v1/admin/**` and ownership checks (`userId == principal.id`) on `/cart`, `/wishlist`, `/addresses`, `/orders`, `/invoices`. |
| **CORS Policy** | Strict allowlist (`http://localhost:4200` in dev; configured origins in prod). Wildcard `*` with credentials is prohibited. |
| **Input Validation** | Bean Validation (`@Validated(ValidationSequence.class)`) on all `*Form` classes; parameterized Spring Data JPA queries prevent SQL injection. |
| **Security Headers** | `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Content-Security-Policy`, `Referrer-Policy`. |
| **Secrets Management** | `JWT_SECRET` and DB credentials injected via environment variables (`${JWT_SECRET}`), never committed to source control. |
| **Error Masking** | `GlobalExceptionHandler` maps all exceptions to `ApiResponseDto<Void>` without leaking stack traces or SQL details. |

---

## 5. Package & Module Structure

### Backend (`backend/src/main/java/com/amazon/mvp/`)

The implemented backend is a layered Spring MVC application, organized primarily by technical responsibility:

- `controller/` â€” Address, admin, auth, cart, invoice, order, payment, product, user, and wishlist HTTP endpoints.
- `service/` â€” Business interfaces and implementations, SMTP OTP delivery, scheduled reservation/credential cleanup, and admin workflows.
- `repository/` â€” Spring Data repositories and read projections.
- `entity/` â€” User, catalog, cart, wishlist, address, order, payment, reservation, invoice, and authentication persistence models.
- `dto/` and `form/` â€” Response/read models and validated API request models.
- `security/`, `validation/`, `config/`, `converter/`, `constants/`, `enums/`, and `exception/` â€” Cross-cutting application behavior and contracts.

This is not currently a package-per-domain layout. See `LLD.md` and `BACKEND_AUDIT.md` for the exact entity inventory and persistence details.

---

## 6. Non-Functional Targets

- **API Latency:** P95 < 200ms for catalog search/detail; P95 < 500ms for checkout & PDF generation.
- **Database Portability:** 100% Flyway-managed DDL compatible with both H2 (`MODE=PostgreSQL`) and PostgreSQL 16+.
- **API Contract Fidelity:** OpenAPI 3.1.0 (`docs/api/openapi.yaml`) serves as the single source of truth for backend controllers and Angular TypeScript models.
