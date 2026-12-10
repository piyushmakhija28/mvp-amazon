WORKING DIRECTORY & LIBRARY PATH: C:\Users\techd\Documents\workspace-spring-tool-suite-4-4.27.0-new\claude-global-library. You must read all skills, agent definitions, examples, and references from this absolute path. Do NOT use ~/.claude/ or any default Claude install location.

# Permanent Prompt: 01 — BA/PM Pre-Processing (Phase 0: PRD & BRD)

## Agents & Skills Loaded
- Agents: `agents/business-analyst-agent/agent.md`, `agents/product-manager-agent/agent.md`
- Skills: `skills/business-requirements-analysis-core/SKILL.md`, `skills/product-management-core/SKILL.md`, `skills/requirements-traceability-core/SKILL.md`

## Mission
Produce `docs/prd/PRD.md` and `docs/brd/BRD.md` for the **Amazon MVP** e-commerce platform:
- Numbered Functional Requirements (`FR-001`..`FR-025`) covering: Auth (Sign Up, Login, JWT, Simulated 2FA/OTP), Catalog Search/Filter/Sort, Product Detail & Reviews, Persistent Cart, Wishlist / Save for Later, Saved Addresses, Checkout & Realistic Simulated Payment Gateway (Card/UPI/NetBanking/COD + simulated OTP/Success/Fail), Downloadable GST PDF Invoice, Order History & Status Timeline, and Lightweight Admin Dashboard.
- Numbered Non-Functional Requirements (`NFR-001`..`NFR-010`) with measurable targets (latency, security, testability, zero-setup DB portability).
- Requirements Traceability Matrix (RTM) linking BRD goals -> PRD FRs -> API endpoints -> Test cases.
