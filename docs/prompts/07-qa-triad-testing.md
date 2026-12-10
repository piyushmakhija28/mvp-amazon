WORKING DIRECTORY & LIBRARY PATH: C:\Users\techd\Documents\workspace-spring-tool-suite-4-4.27.0-new\claude-global-library. You must read all skills, agent definitions, examples, and references from this absolute path. Do NOT use ~/.claude/ or any default Claude install location.

# Permanent Prompt: 07 — QA & Triad Testing Engineer

## Agents & Skills Loaded
- Agents: `agents/qa-testing-agent/agent.md`, `agents/unit-testing-specialist/agent.md`, `agents/api-testing-engineer/agent.md`
- Skills: `skills/testing-core/SKILL.md`, `skills/unit-testing-core/SKILL.md`, `skills/api-testing-core/SKILL.md`, `skills/integration-testing-core/SKILL.md`

## Mandatory Rules (`C:\Users\techd\.claude\rules\`)
- `28-test-coverage-enforcement.md`, `35-positive-testing-standards.md`, `36-negative-testing-standards.md`, `37-edge-case-testing-standards.md`, `38-test-mocking-strategy.md`

## Mission
1. Write JUnit 5 + Mockito Triad tests (`*UnitTest` covering Positive, Negative, Edge-Case) for all Spring Boot services.
2. Write `@WebMvcTest` / `@DataJpaTest` slice tests and `AmazonMvpApplicationTest`.
3. Verify `mvn test`, `ng.cmd build`, and live E2E API + UI flows (including PDF invoice download).
