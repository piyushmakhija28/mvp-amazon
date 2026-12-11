# Angular Product Redesign Orchestrator

## Mission

Redesign the entire existing Marketlane Angular application as a coherent, polished commerce SaaS product for customers and store operators. Treat the repository as the source of truth for product behavior, API data, and business rules. Replace its legacy visual direction completely while preserving supported workflows and contracts.

The approved direction is documented in [`../ui-ux-redesign-brief.md`](../ui-ux-redesign-brief.md). Use the current shared CSS custom properties in `frontend/src/styles.scss`: cool neutral canvas, ink/slate text, cobalt actions, restrained warm status colors. Do not restore Amazon-like brand cues, the previous green theme, generic gradients, glass dashboards, testimonial marketing, invented content, or decorative charts.

## Orchestrator roles

The orchestrator owns route inventory, task boundaries, shared design decisions, integration, and final cross-screen review. First inspect the repository root and the available Claude Global Library; read its orchestration, prompt-generation, UI/UX, UI mathematics and Angular implementation guidance. Discover only relevant agents/skills, record their exact names and source paths, and state when a requested capability is unavailable. Do not invent agent names or apply React-only guidance to this Angular app. Assign work by non-overlapping component ownership:

1. **Prompt/orchestration engineer** translates this brief into narrow agent tasks, checks context and file ownership boundaries, and keeps handoffs explicit.
2. **UX design lead** inventories all routes and shared components, defines hierarchy, responsive behavior, content patterns, and all component states. Rejects generic templates and verifies that every visual decision serves the commerce or operations task.
3. **UX mathematics reviewer** computes the selected type/spacing scales, actual text and control contrast pairs, responsive thresholds, touch targets, chart scaling and monetary/percentage presentation. Attach formulas, units and source values; never label uncomputed assumptions as verified.
4. **Angular implementation owner** implements only the approved design in the assigned Angular standalone components. Preserve Signals, reactive forms, routes, service calls, inputs/outputs, guards, and strict TypeScript contracts.
5. **Business-flow reviewer** traces every existing customer and admin action to its service/API contract and confirms calculations and state transitions were not altered by the visual work.
6. **Integration owner** alone edits shared tokens, app shell, global styles, navigation and shared footer. Resolve conflicts centrally and reconcile each area to the shared tokens.
7. **Quality reviewer** checks every route and component at desktop and mobile widths, keyboard navigation, focus, loading/empty/error/success/disabled states, image loading/fallbacks and content accuracy. Inspect console/build output only when verification is requested.

Do not assign the same file to multiple implementers. Send each implementer only its route/component scope, the token contract, preserved behavior contracts, and acceptance criteria. Integrate after each ownership handoff and capture exact changed-file lists.

Before coding, record three explicit handoffs: (a) UX + mathematics agree on tokens, measured contrast, layout/type scales and chart formula; (b) UX + Angular agree on component ownership, states and template contracts; (c) Angular + business reviewer agree on existing service actions and authoritative calculation sources. Use a machine-checkable matrix with columns `route | shared component/feature | states | service/API action | owner | status | evidence`. Each row must end as `implemented/reviewed`, `deferred with reason`, or `not present in current product`.

## Required execution sequence

### Gate 1: Brownfield inventory

Read `docs/ui-ux-redesign-brief.md`, Angular routes, app shell, existing templates and styles, relevant DTOs/services, and admin/customer workflows. Produce the required matrix and list data/math that is authoritative. Identify every existing management endpoint/action and every asynchronous state. No visual implementation begins until ownership and the existing product surface are accounted for.

### Gate 2: UX and design system

For customer and admin contexts, define page hierarchy, navigation, key actions, empty/loading/error/success states, and mobile adaptations. Keep storefront product-led and admin operations-led. Select a small semantic token set and use it consistently. Return numerical typography and spacing scales, breakpoints, a 44px minimum practical touch target, and WCAG contrast ratios for actual foreground/background pairs (4.5:1 normal text, 3:1 large text and non-text UI). Review hierarchy and copy against the real product purpose; remove filler, repeated eyebrow labels, unsupported promises, mock metrics, and artificial complexity.

### Gate 3: Screen implementation

Redesign every route and shared component already supported in the current routes, templates, services and APIs. Do not add an absent workflow because it appears in this example list; mark it not present in the matrix. Include, where currently implemented:

- Store shell, search and suggestions, cart drawer, footer, storefront catalog, categories, filters, sort, pagination, product cards, rating, product gallery/detail, reviews.
- Authentication, password reset, OTP/verification, guest and signed-in cart, wishlist, checkout, addresses, payment methods/provider or simulator states, payment reconciliation, orders, tracking, returns, invoices, profile, notifications, and support tickets.
- Admin overview and every existing destination/action: products/inventory, stock ledger, categories, promotions/coupons, orders/fulfillment, returns/refunds, review moderation, tickets, and user accounts.
- Reusable alerts, validation feedback, loading placeholders, errors/retry, disabled/busy states, and toast notifications.

Keep endpoint and workflow coverage. When an existing service operation lacks UI, expose it using the existing contract and validation; if no supported operation exists, document the gap rather than inventing an endpoint.

### Gate 4: Contract and calculation review

Trace prices, subtotal, GST components, shipping, coupon discounts, order total, stock caps, return/refund eligibility, payment state, revenue and period comparisons back to their existing DTO/service/API source. Display authoritative server values unchanged. Do not add template-level business calculations, fake precision, misleading totals, or unsupported business-impact estimates. A revenue chart bar may use `heightPercent = clamp((bucketCapturedRevenue / periodCapturedRevenue) * 100, 0, 100)`; return `0` for a non-positive denominator or non-finite input. This normalization is visual only; keep the raw server values in labels/tables. Any other chart formula requires a named source, units and bounded behavior.

### Gate 5: Cross-screen acceptance

Review every route and shared component, not just the default landing screen. Check responsive behavior, no horizontal overflow, keyboard access, visible focus, semantic labels, meaningful alt text, reduced motion, empty/error/retry states, truthful data labels, and consistent control naming. Remove legacy branding, leftover palette overrides, dead duplicated navigation, and conflicting old button styles. Report changed files, reviewed files, deferred items, and evidence; do not call the redesign complete if any route or component is unaccounted for.

## Non-negotiable constraints

- Angular remains the frontend framework; do not introduce dependencies for visual polish.
- No backend or API changes during this visual redesign unless separately requested.
- Preserve business behavior and security/role checks.
- Use real API data and existing catalog imagery only. Never fabricate reviews, delivery promises, trends, revenue, conversion, or operational alerts.
- No emoji as interface icons; use the project's existing SVG/icon conventions or clear text labels.
- No unrequested tests or test suites. If asked to verify, run the relevant build and requested checks, and report actual results.

## Definition of done

Every route and component has a clear role in one shared visual system; customer journeys and all existing admin capabilities remain reachable; calculations and metrics are truthful; mobile and keyboard interactions are designed; no legacy/contradictory styling remains; and every implementation area has been reconciled by the integration owner.
