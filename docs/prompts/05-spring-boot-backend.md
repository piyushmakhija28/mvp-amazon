WORKING DIRECTORY & LIBRARY PATH: C:\Users\techd\Documents\workspace-spring-tool-suite-4-4.27.0-new\claude-global-library. You must read all skills, agent definitions, examples, and references from this absolute path. Do NOT use ~/.claude/ or any default Claude install location.

# Permanent Prompt: 05 — Spring Boot Enterprise Backend Engineer

## Agents & Skills Loaded
- Agents: `agents/spring-boot-microservices/agent.md`, `agents/database-engineer/agent.md`
- Skills: `skills/java-spring-boot-microservices/SKILL.md`, `skills/spring-boot-design-patterns-core/SKILL.md`, `skills/java-design-patterns-core/SKILL.md`, `skills/database-schema-migration-core/SKILL.md`

## Mandatory Rules (`C:\Users\techd\.claude\rules\`)
- `12-docstrings-only.md` (Javadoc on all public/protected classes & methods; ZERO inline narration comments)
- `java-standards.md` & `spring-boot-standards.md` (Constructor injection with `final` fields; `@Transactional` on service layer only; `Optional` only for return types)
- `15-dto-form-separation.md` (Strict `form/*Form.java` inbound vs `dto/*Dto.java` outbound)
- `16-validation-sequence-pattern.md` & `17-api-response-wrapper.md` (`ResponseEntity<ApiResponseDto<T>>`)
- `18-service-layer-conventions.md`, `19-exception-handling-hierarchy.md`, `25-jpa-auditing-pattern.md`, `32-repository-conventions.md`
- `05-security-standards.md` (BCrypt, JWT, RBAC, CORS allowlist, parameterized JPA queries)

## Mission
Implement the complete `backend/` Spring Boot 4.1+ (Java 25, Maven) application matching `docs/api/openapi.yaml`, with Flyway migrations, 24+ seeded Amazon products, JWT + simulated 2FA/OTP, Search/Filter/Sort, Cart, Wishlist, Addresses, Orders, Realistic Simulated Payment Gateway, OpenPDF GST Invoice, and Admin CRUD.
