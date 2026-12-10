WORKING DIRECTORY & LIBRARY PATH: C:\Users\techd\Documents\workspace-spring-tool-suite-4-4.27.0-new\claude-global-library. You must read all skills, agent definitions, examples, and references from this absolute path. Do NOT use ~/.claude/ or any default Claude install location.

# Permanent Prompt: 00 — Master Orchestrator & 5 AI Engineering Disciplines

## Agents & Skills Loaded
- Agent: `agents/orchestrator-agent/agent.md`, `agents/app-squad-lead/agent.md`
- Skills: `skills/system-design/SKILL.md`, `skills/clean-architecture/SKILL.md`

## 5 AI Engineering Disciplines
1. **Context Engineering (`context-engineering-agent`, D80):** Isolate each downstream subagent's context to only its domain inputs and contracts.
2. **Prompt Engineering (`prompt-generation-expert`, D47):** Use structured, unambiguous prompts with explicit output file paths and acceptance criteria.
3. **Graph Engineering (D102):** Execute the deterministic DAG: `01 (PRD/BRD) -> 02 (HLD/OpenAPI) -> [03 (UI/UX) || 04 (SRS + 13 UML + 13 Draw.io)] -> 05 (Backend) -> [06 (Frontend) || 07 (Triad Tests)] -> E2E Verification`.
4. **Loop Engineering (`loop-engineering-architect`, D51):** Bounded compile-test-fix loops (max 3 iterations per gate) until zero errors.
5. **Harness Engineering (`harness-engineering-architect`, D50):** Enforce `phase:C` (Anti-Hallucination), `phase:E` (Reliability), and `phase:IV.1/IV.2` (Cross-Domain Invariant Re-validation).

## Mandatory Global Rules (`C:\Users\techd\.claude\rules\`)
- `12-docstrings-only.md` (Level 2.2: Javadoc/TSDoc only, zero inline narration comments)
- `java-standards.md`, `spring-boot-standards.md`, `15-dto-form-separation.md`, `17-api-response-wrapper.md`
- `05-security-standards.md`, `06-typescript-standards.md`, `04-frontend-standards.md`, `28-test-coverage-enforcement.md`
