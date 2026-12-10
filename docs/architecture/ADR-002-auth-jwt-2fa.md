# ADR-002: Authentication Strategy — Stateless JWT + Simulated 2FA/OTP

- **Status:** Accepted
- **Date:** 2026-12-09
- **Deciders:** Solution Architect, API Security Auditor

---

## 1. Context

The platform requires secure user authentication, role-based access control (`CUSTOMER`, `ADMIN`), and multi-factor verification (2FA/OTP) for login without depending on paid external SMS/SMTP providers (e.g., Twilio, SendGrid) in the MVP environment.

## 2. Decision

We will implement **Stateless JWT Authentication** combined with an **Internal Simulated 2FA/OTP Challenge Flow**:

1. **Password Security:** Passwords are hashed using `BCryptPasswordEncoder` (cost factor 12).
2. **Two-Step Login Flow:**
   - **Step 1 (`POST /api/v1/auth/login`):** Validates email & password. If valid and 2FA is enabled on the account, generates a 6-digit numeric OTP, hashes it with BCrypt/SHA-256, stores it in `otp_tokens` with a **5-minute TTL** and `maxAttempts = 5`, and returns `AuthChallengeDto` (`challengeId`, `requires2fa: true`, `maskedDestination`, and `devOtpHint` only when `app.auth.otp.expose-dev-hint=true` in `dev` profile).
   - **Step 2 (`POST /api/v1/auth/verify-2fa`):** Validates `challengeId` + 6-digit `otpCode`. On success, invalidates the OTP token and issues `AuthTokenDto` containing:
     - `accessToken`: Signed JWT (HS256, 15-minute TTL) with claims `sub` (userId), `email`, `role`, `iat`, `exp`.
     - `refreshToken`: Opaque/JWT token (7-day TTL) stored hashed in `refresh_tokens` table to support rotation and explicit logout revocation.
3. **RBAC Enforcement:** Spring Security `SecurityFilterChain` + `@EnableMethodSecurity` (`@PreAuthorize("hasRole('ADMIN')")`) protects `/api/v1/admin/**`.
4. **Rate Limiting & Lockout:** OTP verification locks out the challenge after 5 failed attempts; login endpoints are rate-limited per IP.

## 3. Alternatives Considered

| Option | Pros | Cons | Verdict |
| :--- | :--- | :--- | :--- |
| **Session Cookies (Stateful)** | Simple revocation | Harder to scale horizontally & decouple SPA | Rejected |
| **External OAuth2 / Twilio OTP** | Production-ready SMS | Requires API keys & paid accounts for local MVP | Rejected for MVP |
| **Stateless JWT + Simulated 2FA (Chosen)** | Zero external dependencies, realistic UX, clean upgrade path to real SMTP/SMS | `devOtpHint` must be strictly disabled in `prod` | **Accepted** |

## 4. Consequences

- **Positive:** Full 2FA UX is testable end-to-end in Swagger, Angular SPA, and automated QA tests without external credentials.
- **Security Guardrail:** `app.auth.otp.expose-dev-hint` defaults to `false` in `application-prod.yml` and `application.yml`, enabled only in `application-dev.yml`.
