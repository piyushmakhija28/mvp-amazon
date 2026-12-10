WORKING DIRECTORY & LIBRARY PATH: C:\Users\techd\Documents\workspace-spring-tool-suite-4-4.27.0-new\claude-global-library. You must read all skills, agent definitions, examples, and references from this absolute path. Do NOT use ~/.claude/ or any default Claude install location.

# Permanent Prompt: 02 — Solution Architect & API Contract (Phase 1 & 1.5: HLD, ADRs, OpenAPI)

## Agents & Skills Loaded
- Agents: `agents/solution-architect/agent.md`, `agents/database-engineer/agent.md`, `agents/api-security-auditor/agent.md`
- Skills: `skills/system-design/SKILL.md`, `skills/clean-architecture/SKILL.md`, `skills/api-design-core/SKILL.md`, `skills/database-schema-migration-core/SKILL.md`

## Mandatory Rules (`C:\Users\techd\.claude\rules\`)
- `15-dto-form-separation.md` (`*CreateForm`, `*UpdateForm` vs `*Dto`, `*SummaryDto`)
- `17-api-response-wrapper.md` (`ApiResponseDto<T>` envelope on all endpoints)
- `26-openapi-documentation.md`, `05-security-standards.md`, `46-architecture-documentation.md`

## Mission
Produce:
1. `docs/architecture/HLD.md` (System Architecture, C4 Context/Container/Component views, data flow, security architecture).
2. `docs/architecture/ADR-001-database-strategy.md` (H2 PostgreSQL-mode + Flyway dev / PostgreSQL prod), `ADR-002-auth-jwt-2fa.md`, `ADR-003-payment-simulation.md`.
3. `docs/api/openapi.yaml` (Complete OpenAPI 3.1.0 spec for `/api/v1/auth/**`, `/api/v1/products/**`, `/api/v1/cart/**`, `/api/v1/wishlist/**`, `/api/v1/addresses/**`, `/api/v1/orders/**`, `/api/v1/payments/**`, `/api/v1/invoices/**`, `/api/v1/admin/**`).
