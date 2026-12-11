# Marketlane product redesign brief

## Direction

Redesign the complete Angular product experience for customers and store operators. Treat the existing application as a source of product behavior and data contracts, not as a visual template. Replace the legacy Amazon-like chrome and earlier green editorial styling with a clear, contemporary commerce SaaS identity: cool neutral canvas, ink/slate typography, confident cobalt actions, and restrained warm status accents. Keep product imagery and operational data as the visual focus.

The customer experience should feel like a considered, modern commerce product: fast product discovery, clear product comparison, confidence during checkout, and a legible account/order workspace. The admin experience should feel like a full retail operations console that helps an operator understand store health, detect issues, and act across every existing admin capability.

## Visual system

- Use semantic CSS custom properties from `frontend/src/styles.scss`; component styles must consume the shared tokens instead of defining a competing palette.
- Core palette: ink `#152033`, cobalt `#3B63E6`, canvas `#F3F5F9`, white surfaces, slate secondary text, and restrained coral/amber for status and warnings.
- Use Inter/system sans for readable interface text. Distinguish page titles, section titles, labels, body text and metadata by scale and weight; keep ordinary text at 16px or larger where space allows.
- Use a consistent 4/8px spacing rhythm, purposeful radii, quiet borders and sparing elevation. Do not put every region in an identical card.
- No generic gradient hero, glassmorphism, gratuitous animation, fake reviews, invented marketing claims, synthetic data or decorative dashboard charts. Do not use emoji as interface icons.
- Use authentic catalog images already supplied by the app and preserve their aspect ratio. If an image is unavailable, provide a quiet, intentional fallback.

## Screen and component coverage

Redesign every route and shared component, including navbar/search/suggestions/cart drawer, footer, category and filter controls, product cards and rating, product detail/gallery/reviews, sign in and verification, cart and wishlist, checkout/payment/OTP, orders/invoices, profile/address/support, admin overview and all admin management sections, and toast/feedback states.

For every asynchronous or interactive surface, review loading, empty, error/retry, success, disabled, validation, selected, busy, keyboard-focus and narrow-screen states. Make actions explicit and consistent in wording. Keep navigation and forms operable by keyboard; use semantic HTML, visible focus, useful labels and practical touch targets. Respect reduced motion and avoid horizontal overflow.

## Admin operations requirements

- Preserve and visibly expose all existing admin areas and actions already supported by routes, services, APIs and component state. The admin should be able to navigate to every current management capability without hunting through an unrelated tab or hidden control.
- Give the overview an operational hierarchy: period-aware business metrics, urgent alerts/queues, recent activity and clear paths into the relevant management area.
- Show business impact only when the API supplies the underlying data. Keep period, timezone and baseline labels attached to metrics. When an endpoint does not provide a measure (for example, conversion tracking), say so plainly instead of estimating it.
- Make data-heavy tables usable on mobile and expose useful summary context and actions without hiding the complete record details.

## Preservation and math rules

- Preserve Angular routes, inputs/outputs, service and API contracts, role guards, authentication, business rules and all existing customer/admin workflows.
- Keep prices, tax, discounts, delivery, stock limits, order totals, analytics, return eligibility and payment status grounded in the existing services/backend response. Do not recalculate authoritative totals in a template or invent policy thresholds.
- Preserve intentional UI-owned calculations only where already defined (for example quantity controls or progress derived from the existing cart rule); label estimates as estimates.
- Do not modify backend/API behavior, add dependencies, or replace the Angular stack for a visual redesign.

## Orchestration and delivery

Use the Claude Global Library UI/UX standard path as the brownfield sequence: inventory existing routes and journeys; agree on the shared visual system and component states; implement in bounded ownership areas; reconcile shared tokens and contracts; then review the entire screen set. UX design and mathematical verification must have an explicit review gate before each implementation area is accepted. Angular implementation owns framework behavior and preserves the existing contracts; UI/UX review owns hierarchy, content clarity, accessibility and responsive behavior.

The root integrator owns shared tokens, app shell, navigation, footer, storefront and final cross-area consistency. Area owners may change only their assigned components and must report the files they touched. Resolve conflicting visual or token choices centrally before merging. Final review must account for every route and shared component, identify untouched surfaces with reasons, and check that financial figures and status labels still come from supported values.
