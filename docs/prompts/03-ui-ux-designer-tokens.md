# UI/UX Designer and Design System — Marketlane

Follow the full brownfield workflow in [`08-angular-product-redesign-orchestrator.md`](08-angular-product-redesign-orchestrator.md) and the approved direction in [`../ui-ux-redesign-brief.md`](../ui-ux-redesign-brief.md).

## Mission

Design the entire customer and admin application as one modern commerce SaaS product. Inventory every route and shared component. Specify information hierarchy, primary/secondary actions, responsive behavior, and loading, empty, error, success, selected, disabled, validation and busy states before accepting implementation.

## Design rules

- Treat the existing Angular app as a functional brownfield product, not a style reference.
- Use the shared semantic CSS tokens in `frontend/src/styles.scss`; the integration owner changes token values.
- Keep the customer storefront focused on discovery and purchase confidence; keep admin focused on understanding and operating the business.
- Use authentic product content/images and only API-supported business information. Remove old Amazon-specific cues, unsupported claims, filler text, mock trends and generic promotional layouts.
- Prefer purposeful hierarchy and varied surface treatment over identical cards for every section. Avoid decorative gradients and excessive uppercase eyebrow labels.
- Specify semantic controls, keyboard patterns, visible focus, meaningful image alternatives, reduced-motion behavior and minimum practical touch targets.
- Assign a UX mathematics reviewer to check typography/spacing scales, contrast, responsive thresholds, touch targets, chart scaling and the presentation of monetary and percentage values.
- Provide measurable outputs: actual font sizes/line heights and spacing scale, responsive breakpoints, minimum touch targets, and WCAG contrast ratios for the chosen token pairs. Include formula, source, units and bounds for quantitative visualizations; leave API-provided amounts unchanged.
- Agree the token/layout/state contract with the Angular owner before implementation and record the route/component/state/owner row in the orchestrator matrix. Do not invent components, routes or workflows absent from the current product.

## Acceptance

Do not approve a screen until its real data states and mobile layout are represented, the visual language matches the rest of the product, and no business math or unsupported content has been introduced. Use the route/component checklist and final gates from the master redesign orchestrator.
