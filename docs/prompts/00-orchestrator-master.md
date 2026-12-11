# Master Orchestrator — Marketlane Angular Product

For a complete UI/UX redesign, use [`08-angular-product-redesign-orchestrator.md`](08-angular-product-redesign-orchestrator.md) as the authoritative workflow and [`../ui-ux-redesign-brief.md`](../ui-ux-redesign-brief.md) as the approved visual/product direction.

## Orchestration rules

- At task start, inspect the repository root Claude Global Library. Discover and read only the relevant prompt-engineering, UI/UX, UI mathematics, Angular, business-flow and review guidance; record actual agent/skill names and file paths. Never fabricate roles or apply React-only guidance.
- This is an existing Angular 20 standalone application. Begin in brownfield mode: inventory routes, component owners, data/API contracts, workflows and authoritative calculations before assigning implementation.
- Run separate UX design, UX mathematics, Angular implementation, business-flow review and integration review responsibilities. Each implementation agent gets one bounded, non-overlapping file scope and an explicit handoff checklist.
- Establish one shared token contract before component implementation. The integration owner owns `frontend/src/styles.scss`, app shell, navigation and footer; area owners consume the semantic tokens.
- UX and mathematical review must precede implementation acceptance. Angular code review verifies preserved component contracts, routes, services, guards and state transitions.
- Integrate in small ownership batches. Resolve conflicting design decisions centrally, then inspect the complete customer and admin experience at desktop and mobile sizes.
- Do not claim completion until every route, shared component, admin destination, interaction state and existing service capability is accounted for.
- Maintain a matrix: `route | shared component/feature | states | service/API action | owner | status | evidence`. Complete each row as implemented/reviewed, deferred with reason, or not present in current product.
- UX/math, UX/Angular and Angular/business-reviewer handoffs must be recorded before implementation. Math outputs include actual contrast pairs/ratios, numerical type and spacing scales, mobile breakpoints, target sizes and source/formula/units for financial and chart data.

## Visual/product source of truth

Use a crisp commerce SaaS visual system: cool neutral surfaces, ink/slate text, cobalt actions and restrained warm status accents. Keep the storefront product-led and the admin interface operations-led. Treat old Amazon-inspired styling and previous visual directions as retired. Avoid template-like card grids, gratuitous gradients, glassmorphism, invented data or filler copy.

## Behavior and data preservation

Preserve every existing customer/admin workflow, API/service contract, route, authorization check and business rule. Monetary values, tax, delivery, discounts, inventory, payment, order and analytics data must come from current services/backend responses. Do not recalculate authoritative values in templates or fabricate unavailable metrics. If a service operation exists without a user-facing action, expose it only through its supported contract; document genuine API gaps.

## Completion report

Report the touched files by ownership area, routes/components reviewed, service capabilities surfaced, behavior/math preserved, responsive/accessibility review evidence, remaining constraints and any build/check results actually obtained. Do not add or run tests unless explicitly requested.
