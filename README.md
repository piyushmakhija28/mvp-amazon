# Marketlane

Marketlane is a full-stack commerce application with an Angular storefront and a Java Spring Boot REST API. It includes catalog search and filters, guest and signed-in carts, wishlist and account flows, checkout and payment simulation/provider integration, order fulfillment, invoices, and an administrator workspace.

## Stack

- **Frontend:** Angular 20, standalone components, Signals, RxJS, and Playwright.
- **Backend:** Java 25, Spring Boot 4, Spring Data JPA/Hibernate, Flyway, Spring Security, and JWT.
- **Databases:** H2 for local development and isolated tests; PostgreSQL for production and PostgreSQL validation.
- **API contract:** [OpenAPI](docs/api/openapi.yaml). See the [backend runbook](docs/RUNBOOK.md) for environment configuration and database setup.

## Run locally

Start the backend in one terminal:

```powershell
cd backend
mvn spring-boot:run
```

Start the Angular development server in another terminal:

```powershell
cd frontend
npm ci
npm start
```

The application runs at `http://localhost:4200`; the Angular development proxy forwards `/api` requests to the backend on port `8080`.

## Verify

```powershell
# Backend tests use the isolated test profile and H2 by default.
cd backend
mvn test

# Frontend build and unit tests.
cd ../frontend
npm run build
npm test -- --watch=false --browsers=ChromeHeadless
```

PostgreSQL test-database setup, deployment profiles, API examples, and operational guidance are documented in [`docs/RUNBOOK.md`](docs/RUNBOOK.md).

For the implementation inventory and prioritized remaining commerce/admin workflows, see the [feature gap audit](docs/FEATURE_GAP_AUDIT.md).

## Security

Do not commit `.env` files, local database files, credentials, or production secrets. Production database and JWT settings must be supplied through environment variables; configure payment and OTP delivery credentials separately using the runbook.
