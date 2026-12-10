# Low-Level Design (LLD) â€” Amazon MVP E-Commerce Platform

> **Version:** 1.0.0 | **Status:** Current implementation reference | **Last Updated:** 2026-12-10
> **Ground Truth:** `backend/src/main/java/com/amazon/mvp/**`, `frontend/src/app/**`, `docs/architecture/HLD.md`, `docs/api/openapi.yaml`

---

## 1. Spring Boot Package Architecture (`com.amazon.mvp`)

The backend is a layered Spring MVC application under the root package `com.amazon.mvp`. Its current source is organized primarily by technical responsibility (`controller/`, `service/`, `repository/`, `entity/`, `form/`, and `dto/`), with cross-cutting packages for security, validation, configuration, conversion, enums, exceptions, and constants. The business services coordinate these layers; the codebase is not currently split into separate domain packages.

```text
backend/src/main/java/com/amazon/mvp/
â”œâ”€â”€ AmazonMvpApplication.java
â”œâ”€â”€ config/       # Application/security/bootstrap configuration
â”œâ”€â”€ constants/    # Validation and service messages
â”œâ”€â”€ controller/   # Address, admin, auth, cart, invoice, order, payment, product, user, wishlist APIs
â”œâ”€â”€ converter/    # API/domain conversion helpers
â”œâ”€â”€ dto/          # API response and read models
â”œâ”€â”€ entity/       # User, Product, Order, PaymentTransaction, Invoice, and related persistence entities
â”œâ”€â”€ enums/        # Role, order/payment, inventory and domain states
â”œâ”€â”€ exception/    # Domain exceptions and global HTTP error handling
â”œâ”€â”€ form/         # Request models and Bean Validation constraints
â”œâ”€â”€ repository/   # Spring Data JPA repositories and projections
â”œâ”€â”€ security/     # JWT, request context, rate limiting, security filters/utilities
â”œâ”€â”€ service/      # Business interfaces and implementations (including cleanup tasks)
â””â”€â”€ validation/   # Ordered validation groups and validators
```

The persistence model currently contains 16 concrete entities plus the `BaseAuditEntity` mapped superclass: `User`, `Address`, `Product`, `Category`, `Review`, `CartItem`, `WishlistItem`, `Order`, `OrderItem`, `OrderTimeline`, `InventoryReservation`, `PaymentTransaction`, `Invoice`, `InvoiceLine`, `RefreshToken`, and `TwoFactorChallenge`. All concrete entities are mapped through repositories or owned aggregate relationships; `OrderItem` and `InvoiceLine` are persisted through their parent aggregates, while `BaseAuditEntity` is not a standalone table. This inventory is a source-code mapping, not proof that no future product requirement needs another entity.

---

## 2. Strict DTO / Form Separation & Validation Pipeline

In compliance with `15-dto-form-separation.md` and `17-api-response-wrapper.md`:

1. **Inbound Payloads (`*Form`):**
   - Named `*CreateForm`, `*UpdateForm`, or action-specific `*Form` (e.g., `LoginForm`, `OrderCreateForm`, `PaymentInitiateForm`).
   - Controllers use `@Validated(ValidationSequence.class)` on request bodies that declare validation groups; controller methods without request bodies do not require it.
   - `ValidationSequence` enforces deterministic fail-fast validation ordering:
     `NotNullGroup` â†’ `NotEmptyGroup` â†’ `NotBlankGroup` â†’ `LengthGroup` â†’ `PatternGroup`.
   - Forms are API boundary objects and are not used as JPA entities or returned directly in HTTP responses.

2. **Outbound Payloads (`*Dto` / `*SummaryDto`):**
   - Response DTOs separate API serialization from persistence entities and generally use Lombok getters/builders.
   - Summary projections (e.g., `ProductSummaryDto`, `OrderSummaryDto`, `UserSummaryDto`) omit heavy nested collections for list/pagination endpoints.
   - JSON endpoints use the `ApiResponseDto<T>` envelope with `success`, `status`, `message`, `data`, and `timestamp`; binary PDF downloads return `application/pdf` with an attachment header.

---

## 3. Service `@Transactional` Boundaries & Concurrency Control

| Service & Method | Transaction Mode | Atomicity & Business Invariants |
| :--- | :--- | :--- |
| `AuthServices.signUp(SignUpForm)` | `@Transactional` | Normalizes email to lowercase, enforces uniqueness, hashes password via `BCryptPasswordEncoder`, persists `User` (`Role.CUSTOMER`, `twoFactorEnabled=true`). |
| `AuthServices.login(LoginForm)` / `resend2fa(ResendOtpForm)` | `@Transactional` | Persists a BCrypt-hashed six-digit challenge and atomically queues an AES-GCM-encrypted outbox message in production; SMTP runs asynchronously outside the request transaction with bounded retries and expiry. Local dev/test may expose `devOtpHint`. |
| `AuthServices.verify2fa(VerifyOtpForm)` | `@Transactional` | Verifies `TwoFactorChallenge` is unconsumed & unexpired (5-min TTL), marks `consumed=true`, persists new `RefreshToken` (7-day TTL), and issues JWT pair atomically. |
| `OrderServices.createOrder(OrderCreateForm)` | `@Transactional(REQUIRES_NEW)` | Uses submitted lines as the source of truth (they need not equal the persistent cart), validates active products, available stock and configured HSN policy, snapshots shipping and tax data, persists immutable order items, and atomically reserves all requested inventory for 15 minutes. Any line reservation failure rolls back the complete checkout. |
| `OrderServices.listMyOrders(...)` / `getOrderById(...)` | `@Transactional(readOnly = true)` | Read-only snapshot; enforces ownership (`order.user.id == principal.id`) or `ADMIN` role. |
| `OrderServices.cancelOrder(Long)` | `@Transactional` | Locks the order before payments and reservations, rejects cancellation after shipment, invalidates pending payment challenges, cancels uncollected COD or requests an idempotent full Razorpay refund for a captured payment, and releases an active hold or restocks a consumed reservation exactly once. Provider completion is reconciled by signed, deduplicated webhooks. |
| `PaymentServices.initiatePayment(PaymentInitiateForm)` | `@Transactional` | Locks the order before payment rows, checks idempotency, extends/reacquires the hold through the five-minute online OTP window, or consumes the hold immediately for COD (maximum INR 50,000). Simulator OTP delivery queues transactionally in production; Razorpay online methods return server-priced Checkout data. COD confirms the order, issues an invoice, reconciles purchased cart quantities, and creates `COLLECTION_PENDING`. |
| `PaymentServices.verifyPayment(PaymentVerifyForm)` / `verifyRazorpayPayment(RazorpayPaymentVerifyForm)` | `@Transactional` | Simulator mode enforces OTP expiry/attempt limits. Razorpay mode verifies checkout signature, fetches and validates provider order, amount, and currency, then captures authorized funds. Only a verified captured payment settles stock/order/invoice; ambiguous capture state enters `RECONCILIATION`. Both modes preserve atomic reservation consumption and cart reconciliation. Expired holds are cleaned by a scheduled task in production. |

---

## 4. `SecurityConfig` & `JwtAuthenticationFilter` Chain

```mermaid
sequenceDiagram
    autonumber
    participant Client as Angular SPA / Client
    participant Filter as JwtAuthenticationFilter<br/>(OncePerRequestFilter)
    participant JwtSvc as JwtService (JJWT 0.12.6)
    participant UDS as CustomUserDetailsService
    participant SecCtx as SecurityContextHolder
    participant Chain as SecurityFilterChain

    Client->>Filter: HTTP Request (Authorization: Bearer <token>)
    alt Missing or non-Bearer header
        Filter->>Chain: filterChain.doFilter(req, res) (Anonymous)
    else Bearer header present
        Filter->>JwtSvc: extractEmail(token)
        alt Email extracted & SecurityContext empty
            Filter->>UDS: loadUserByUsername(email)
            UDS-->>Filter: CustomUserDetails (authorities, enabled)
            Filter->>JwtSvc: isTokenValid(token, username)
            alt userDetails.isEnabled() && valid
                Filter->>SecCtx: setAuthentication(UsernamePasswordAuthenticationToken)
            end
        end
        Note over Filter,SecCtx: Any JWT exception clears SecurityContextHolder
        Filter->>Chain: filterChain.doFilter(req, res)
    end
    Chain-->>Client: 401 JSON (AuthenticationEntryPoint) or 403 JSON (AccessDeniedHandler) on failure
```

### Filter Chain Rules (`SecurityConfig.java`)
- **Session Policy:** `SessionCreationPolicy.STATELESS` (no `HttpSession`).
- **CSRF & Headers:** CSRF disabled for stateless Bearer JWT; `X-Frame-Options: SAMEORIGIN` enabled to support `/h2-console/**` in `dev`.
- **CORS:** Strict origin allowlist from `app.cors.allowed-origins` (`http://localhost:4200,http://127.0.0.1:4200` in dev) with `allowCredentials = true`.
- **Route Authorization:**
  - `permitAll()`: `/api/v1/auth/{signup,login,verify-2fa,resend-2fa,refresh}`, `/v3/api-docs/**`, `/swagger-ui/**`, `/swagger-ui.html`, `/actuator/health`, `/h2-console/**`, and `GET /api/v1/products/**`.
  - `hasRole("ADMIN")`: `/api/v1/admin/**`.
  - `authenticated()`: All remaining `/api/v1/**` endpoints.

---

## 5. Persistent GST Invoice Snapshot and PDF

`InvoiceServicesImpl` serves invoice metadata and PDFs from persisted `Invoice` and `InvoiceLine` snapshots using **OpenPDF 2.0.3** (`com.lowagie.text.*`).

1. **Eligibility and ownership:** `InvoiceServiceHelper.loadOrCreateInvoice` verifies the current user's order access, locks the order, and rejects orders outside the paid, confirmed, shipped, or delivered states. An existing invoice is read as-is; an eligible legacy order without one can receive a snapshot.
2. **Issuance:** `InvoiceIssuanceService` runs inside the caller's transaction. It stores seller identity/address/GSTIN, buyer and shipping snapshots, place of supply, totals, and line-level product, SKU, HSN, price, quantity, taxable amount, GST rates/components, and total. `Invoice` and `InvoiceLine` are immutable after insertion. Normal payment settlement issues the invoice in the same transaction as order/payment state changes.
3. **PDF rendering:** The A4 PDF uses persisted invoice fields, with an eight-column item table for item, HSN, quantity, unit price, GST rate, GST amount, and line total; totals render taxable subtotal, applicable CGST/SGST/IGST, shipping, and grand total. Tax rates come from the invoice snapshot and are not hard-coded to 18%.
4. **Output:** `InvoiceController` streams `application/pdf` with an attachment header. HTTP tests verify snapshot stability, tax details, content, and rollback when invoice persistence fails. Historical rows cannot recover seller identity or line HSN values that were never stored before the snapshot migration; migrations preserve that limitation rather than inventing values.
## 6. Angular 20.3 Signals State Architecture

The frontend (`frontend/src/app/`) uses **Standalone Components**, **functional HTTP interceptors/guards**, and **Angular Signals** (`signal()`, `computed()`, `.asReadonly()`) for zero-boilerplate reactive state without NgRx:

```mermaid
flowchart LR
    Comp["Standalone Feature Components<br/>(home, catalog, product-detail, cart,<br/>checkout, orders, auth, admin)"]
    AuthSvc["AuthService<br/>_currentUser, _accessToken<br/>computed: isAuthenticated, isAdmin"]
    CartSvc["CartService<br/>_cart signal<br/>computed: itemCount"]
    WishSvc["WishlistService<br/>_wishlist signal"]
    ToastSvc["ToastService<br/>_toasts signal"]
    Interceptor["authInterceptor (HttpInterceptorFn)<br/>Injects Bearer JWT; handles 401 reset"]
    ApiClient["ApiClientService<br/>Unwraps ApiResponseDto<T>.data"]

    Comp -->|"reads signals / calls methods"| AuthSvc
    Comp --> CartSvc
    Comp --> WishSvc
    Comp --> ToastSvc
    AuthSvc --> ApiClient
    CartSvc --> ApiClient
    WishSvc --> ApiClient
    ApiClient --> Interceptor
```

### Key Frontend Design Patterns
- **Encapsulated Writable Signals:** Services keep `_state = signal(...)` `private readonly` and expose `readonly state = this._state.asReadonly()` plus derived `computed()` signals (`AuthService.isAuthenticated`, `AuthService.isAdmin`, `CartService.itemCount`).
- **Session Persistence:** `AuthService` synchronizes `_accessToken` and `_currentUser` with `localStorage` (`amazon_mvp_access_token`, `amazon_mvp_refresh_token`, `amazon_mvp_user`).
- **401 Auto-Recovery (`authInterceptor`):** Attaches `Authorization: Bearer <token>` to all non-auth requests; on HTTP `401`, atomically clears `AuthService`, resets `CartService` and `WishlistService` local signals, and redirects to `/auth/login?returnUrl=...`.
- **Route Protection:** Functional `authGuard` and `adminGuard` read `AuthService.isAuthenticated()` and `AuthService.isAdmin()` synchronously.
