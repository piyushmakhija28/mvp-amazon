# Security Threat Model Ã¢â‚¬â€ Amazon MVP E-Commerce Platform

> **Version:** 1.0.0 | **Status:** Approved | **Last Updated:** 2026-12-09
> **Compliance:** `05-security-standards.md`, `31-security-authentication.md`
> **Ground Truth:** `SecurityConfig.java`, `JwtAuthenticationFilter.java`, `AuthService.java`, `PaymentService.java`, `OrderService.java`, `InvoiceService.java`, `application*.yml`

---

## 1. Trust Boundaries & Attack Surface

```mermaid
flowchart LR
    Browser["Untrusted Client<br/>(Angular 20.3 SPA / API Caller)"]
    Edge["Trust Boundary 1: HTTP/CORS + SecurityFilterChain"]
    AuthFilter["JwtAuthenticationFilter<br/>(Bearer HS256 JWT)"]
    App["Trust Boundary 2: @RestController + @Validated(ValidationSequence)<br/>& @PreAuthorize / Ownership Checks"]
    DB[("Trust Boundary 3: JPA Parameterized Queries<br/>H2 (Dev) / PostgreSQL (Prod)")]

    Browser -->|"HTTPS JSON + Bearer JWT"| Edge --> AuthFilter --> App --> DB
```

### Exposed Surfaces
1. **Public Auth Endpoints:** `/api/v1/auth/{signup,login,verify-2fa,resend-2fa,refresh}` (credential and challenge routes are rate-limited per process).
2. **Public Catalog Endpoints:** `GET /api/v1/products/**`.
3. **Authenticated Customer Endpoints:** `/api/v1/{cart,wishlist,addresses,orders,payments,invoices,reviews}/**` (payment OTP verification/confirmation also has per-process limits).
4. **Privileged Admin Endpoints:** `/api/v1/admin/**` (`hasRole("ADMIN")`).
5. **Dev-Only Surfaces:** `/h2-console/**`, `/swagger-ui.html` (disabled/restricted in `prod`).

---

## 2. STRIDE Threat Model Analysis

| Threat Category | Target / Scenario | Existing Mitigation in Codebase | Residual Risk & Recommended Hardening |
| :--- | :--- | :--- | :--- |
| **S â€” Spoofing** | Forged JWTs, brute-forced passwords, or bypassed 2FA OTPs | HS256 JWT validation; BCrypt password hashing; SecureRandom OTP with expiry, single-use state, and bounded attempts; production disables OTP hints and requires an external JWT secret. | **Medium:** App rate limits are per-process and source-IP based. Apply shared limits at a trusted ingress; forwarded client addresses are not trusted automatically. |
| **T Ã¢â‚¬â€ Tampering** | Client alters product prices, GST totals, or order status in checkout payload | `OrderService.createOrder` ignores client prices and recalculates subtotal, 18% GST (`9% CGST + 9% SGST`), shipping fee, and `grandTotal` server-side from `Product.price`. `ValidationSequence` rejects malformed payloads. | **Low:** Ensure `Product` price updates by Admin do not retroactively mutate existing `OrderItem` snapshots (already mitigated via `OrderItem.unitPrice` snapshot). |
| **R Ã¢â‚¬â€ Repudiation** | Customer denies placing an order or double-submits payment | `PaymentService.initiatePayment` enforces unique `idempotencyKey`; `orders` and `payments` record `created_at`, `updated_at`, `processed_at`, and `transaction_id`; `order_timeline` tracks status changes. | **Low:** Add structured security audit logging for login, 2FA failures, admin mutations, and order cancellations (`27-centralized-logging.md`). |
| **I â€” Information Disclosure** | Stack traces, SQL errors, PII, or payment card numbers leaked | Global exception handling masks unexpected errors; payment instruments are masked; V6 removes plaintext refresh tokens and active OTPs; production disables H2 console and OTP hints. | **Medium:** Browser access tokens in local storage remain exposed to successful XSS. Review CSP and consider secure HttpOnly cookie-based token delivery before public launch. |
| **D â€” Denial of Service** | Catalog pagination abuse, OTP flood, or large PDF/query exhaustion | Product/order page sizes are clamped; open-in-view is disabled; bounded per-process source-IP limits cover public auth and payment OTP POST endpoints. | **Medium:** Limits are not shared across replicas and invoice PDF generation has no app-level limiter. Apply shared ingress limits and ingress request/body/time limits. |
| **E Ã¢â‚¬â€ Elevation of Privilege** | Customer accesses `/api/v1/admin/**` or another user's order/invoice/payment (IDOR) | `SecurityConfig` enforces `.requestMatchers("/api/v1/admin/**").hasRole("ADMIN")`; `OrderService.getOrderEntityForUser`, `PaymentService.verifyOwnership`, and `InvoiceService.loadEligibleOrder` verify `user.id == principal.id` or `ADMIN`. | **Low:** Verified ownership checks across orders, payments, addresses, cart, wishlist, and invoices. |

---

## 3. OWASP Top 10 (2021) Compliance Matrix

| OWASP Category | Status | Implementation Evidence & Controls |
| :--- | :---: | :--- |
| **A01: Broken Access Control** | Compliant | `SecurityConfig` denies by default (`.anyRequest().authenticated()`), enforces `hasRole("ADMIN")` on `/api/v1/admin/**`, and service-layer ownership checks prevent IDOR on orders, invoices, payments, cart, wishlist, and addresses. |
| **A02: Cryptographic Failures** | Compliant | Passwords hashed with `BCryptPasswordEncoder`; JWTs signed with HMAC-SHA256 (`JJWT 0.12.6`); `SecureRandom` used for 2FA and payment OTPs; secrets externalized via `${JWT_SECRET}` and `${SPRING_DATASOURCE_PASSWORD}`. |
| **A03: Injection** | Compliant | Spring Data JPA parameterized queries prevent SQL injection; Bean Validation (`@Validated(ValidationSequence.class)`) sanitizes all `*Form` inputs; Angular template binding auto-escapes HTML/XSS. |
| **A04: Insecure Design** | Compliant | Server-side price/GST calculation, idempotency keys on `PaymentService.initiatePayment`, single-use 5-min OTP challenges, and immutable `OrderItem` / shipping snapshots. |
| **A05: Security Misconfiguration** | Compliant | `spring.jpa.open-in-view=false`, `ddl-auto=validate`, strict CORS origin allowlist (`app.cors.allowed-origins`), H2 console & `expose-dev-otp` disabled in `application-prod.yml`. |
| **A06: Vulnerable & Outdated Components** | Monitored | Built on Spring Boot `4.1.3` (Java 25), Springdoc `3.2.1`, JJWT `0.12.6`, OpenPDF `2.0.3`, Angular `20.3.36`. Run dependency and frontend audits in CI and keep dependencies patched. |
| **A07: Identification & Authentication Failures** | Partial | Stateless JWT access tokens + DB-backed revocable refresh-token digests + mandatory OTP challenge + disabled-account check + bounded OTP attempts. Credential routes have per-process rate limits; shared edge throttling remains deployment work. |
| **A08: Software & Data Integrity Failures** | Compliant | Flyway versioned migrations (`V1__init_schema.sql`, `V2__seed_data.sql`) with checksum verification; `idempotency_key` unique constraint prevents duplicate payment execution. |
| **A09: Security Logging & Monitoring Failures** | Partial | Unexpected server errors are logged; request IDs propagate through response headers and MDC logs; health probes and admin-only operational metrics are exposed. Structured JSON audit logs and deployment alert routing/thresholds remain deployment work. |
| **A10: Server-Side Request Forgery (SSRF)** | N/A (Low) | Backend does not fetch user-supplied external URLs; product `image_url` values are rendered client-side or stored as inline SVGs. |
