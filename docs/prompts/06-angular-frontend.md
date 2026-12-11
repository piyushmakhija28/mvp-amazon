# Angular Frontend Implementation — Marketlane

Follow the full brownfield workflow in [`08-angular-product-redesign-orchestrator.md`](08-angular-product-redesign-orchestrator.md). Implement only after UX and UX mathematics review have approved the shared design decisions for the assigned scope.

## Stack and boundaries

- Angular 20 standalone SPA, strict TypeScript, Signals and existing RxJS/service patterns.
- Keep existing routes, component inputs/outputs, service/API contracts, role guards, authentication and workflow behavior.
- Shared token/global styles, app shell, navigation and footer belong to the integration owner. Feature owners consume semantic tokens.
- Do not change backend/API behavior or add dependencies for this visual redesign.
- Expose an operation missing from the UI only when its current service/API contract supports it. Do not create new routes or imply features absent from the running product; record unsupported gaps in the redesign matrix.

## Required scope

Implement all assigned states and layouts, including responsive navigation/forms/tables, loading, empty, failure/retry, validation, disabled/busy, success and focus behavior. Preserve source-of-truth values from APIs and services. Do not compute order totals, tax, shipping, discount, payment status or analytics in templates; do not invent unsupported numbers or product claims.

Use semantic HTML, accessible names, keyboard-operable controls, visible focus, useful alt text and reduced-motion support. Avoid AI-template styling, old Amazon-inspired elements, decorative gradients and placeholder copy.

Before coding, agree with UX on component ownership, states, responsive rules and token names. Agree with the business reviewer on data sources and formulas. Update the shared matrix row for each assigned component and include the exact file list in the handoff.

## Handoff

List every changed file and summarize behavior preserved, state coverage, responsive/accessibility decisions and any unresolved service/API limitation. Do not run tests unless explicitly requested; report any build/check result only if actually obtained.
