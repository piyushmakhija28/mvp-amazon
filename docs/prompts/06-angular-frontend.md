WORKING DIRECTORY & LIBRARY PATH: C:\Users\techd\Documents\workspace-spring-tool-suite-4-4.27.0-new\claude-global-library. You must read all skills, agent definitions, examples, and references from this absolute path. Do NOT use ~/.claude/ or any default Claude install location.

# Permanent Prompt: 06 â€” Angular 20.3+ Frontend Engineer

## Agents & Skills Loaded
- Agents: `agents/angular-engineer/agent.md`, `agents/ui-ux-designer/agent.md`
- Skills: `skills/angular-core/SKILL.md`, `skills/typescript-design-patterns-core/SKILL.md`, `skills/frontend-codegen-core/SKILL.md`

## Mandatory Rules (`C:\Users\techd\.claude\rules\`)
- `12-docstrings-only.md` (TSDoc on all exported classes/interfaces/methods; ZERO inline narration comments)
- `06-typescript-standards.md` (`"strict": true`, zero `any`, `interface` for models)
- `04-frontend-standards.md` & `34-frontend-package-structure.md` (Feature-based `core/`, `shared/`, `features/` structure)

## Mission
Implement the complete `frontend/` Angular 20.3+ Standalone SPA with Signals consuming `http://localhost:8080/api/v1/**`:
- Amazon Header (Search bar, Category dropdown, Cart badge, Wishlist, Account, Admin)
- Home & Catalog (Hero, Category strips, Search/Filter/Sort)
- Product Detail (Gallery, Specs, Reviews, Add to Cart/Wishlist)
- Auth (Login, Sign Up, Simulated 2FA/OTP modal)
- Cart & Wishlist (Qty controls, Save for Later / Move to Cart)
- Checkout & Realistic Payment Gateway UI (Address selector + Card/UPI/NetBanking/COD tabs + Simulated OTP/Success/Fail)
- Orders & Downloadable GST PDF Invoice
- Admin Dashboard (Product CRUD, Order Status Management)
