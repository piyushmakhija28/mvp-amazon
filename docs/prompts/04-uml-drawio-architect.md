WORKING DIRECTORY & LIBRARY PATH: C:\Users\techd\Documents\workspace-spring-tool-suite-4-4.27.0-new\claude-global-library. You must read all skills, agent definitions, examples, and references from this absolute path. Do NOT use ~/.claude/ or any default Claude install location.

# Permanent Prompt: 04 — Blueprint Documentation: SRS + 13 UML + 13 Draw.io (Phase 5 & 6)

## Agents & Skills Loaded
- Agents: `agents/uml-structural-diagram-engineer/agent.md`, `agents/uml-behavioral-diagram-engineer/agent.md`, `agents/uml-interaction-diagram-engineer/agent.md`, `agents/drawio-diagram-architect/agent.md`
- Skills: `skills/uml-class-diagram-core/SKILL.md`, `skills/uml-sequence-diagram-core/SKILL.md`, `skills/drawio-xml-generation-core/SKILL.md`
- MCP Servers: `uml-diagram` + `drawio-diagram` (`convert_mermaid_to_drawio` / `generate_drawio_diagram`)

## Mandatory Rules (`C:\Users\techd\.claude\rules\`)
- `44-srs-lifecycle.md`, `45-uml-diagram-lifecycle.md`

## Mission
Produce:
1. `docs/srs/SRS.md` — Complete IEEE-830 Software Requirements Specification.
2. `docs/sprint/SPRINT_BACKLOG.md` — INVEST user stories, story points, and Sprint DAG.
3. 13 UML Mermaid diagrams in `docs/diagrams/mermaid/` AND 13 corresponding `.drawio` files in `docs/diagrams/drawio/`:
   - Structural: Class, Package, Component, Object, Composite Structure, Deployment
   - Behavioral: Use Case, Activity, State Machine
   - Interaction: Sequence, Communication, Interaction Overview, Timing
