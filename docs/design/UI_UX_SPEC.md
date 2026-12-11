# Marketlane UI/UX specification

**Status:** Current redesign direction  
**Target:** Angular 20 standalone SPA  
**Accessibility target:** WCAG 2.1 AA design intent; verify manually before claiming conformance.

This specification replaces the retired Amazon-inspired palette, chrome and screen patterns. The current product and behavior source is `docs/ui-ux-redesign-brief.md`; the orchestration and implementation acceptance criteria are in `docs/prompts/08-angular-product-redesign-orchestrator.md`.

## Product experience

Marketlane has two related but distinct work modes:

- **Storefront:** product-led discovery with clear filters, honest product data, accessible comparison, and a purchase path that keeps price, availability and next steps easy to understand.
- **Operations workspace:** a task-oriented console for understanding store activity, resolving alerts/queues, and reaching every existing management capability.

The shared interface uses a cool neutral canvas, ink/slate text, cobalt actions and restrained semantic status colors. Use real catalog imagery only. Avoid generic dashboard decoration, unsupported claims, gradients used as hierarchy, glass surfaces, fabricated metrics/reviews and repeated all-caps labels.

## Tokens

Tokens are defined in `frontend/src/styles.scss`. Component styles consume the semantic properties rather than duplicating raw palette values.

| Purpose | Token | Current value |
|---|---|---|
| Primary text/brand ink | `--brand-ink` | `#152033` |
| Primary action | `--brand-accent` | `#3B63E6` |
| Hover/strong action | `--brand-accent-strong` | `#284BC4` |
| Page canvas | `--brand-canvas` | `#F3F5F9` |
| Surface | `--brand-surface` | `#FFFFFF` |
| Muted surface | `--brand-surface-muted` | `#F7F8FB` |
| Main text | `--brand-text` | `#172235` |
| Secondary text | `--brand-text-muted` | `#657187` |
| Border | `--brand-border` | `#DCE2EC` |
| Positive / warning / danger | `--brand-positive`, `--brand-warning`, `--brand-danger` | `#147A57`, `#A75A12`, `#C44747` |

Use the shared 4/8px spacing rhythm, `--radius-sm/md/lg`, `--shadow-card`, `--shadow-raised` and `--focus-ring`. Body text uses a 16px base. Prices, quantities, tax breakdowns and totals use tabular numerals.

## Route and component inventory

| Route | Experience | Main components |
|---|---|---|
| `/` | Storefront/catalog | App shell, search/suggestions, category discovery, filters/sort, product grid/cards, pagination, cart drawer |
| `/products/:id` | Product decision and reviews | Gallery, pricing/stock, quantity, purchase actions, product information, review list/form |
| `/auth/login` | Account access | Sign in, registration, recovery, verification and OTP dialogs |
| `/cart` | Cart and saved items | Guest/signed-in cart, quantity/stock controls, wishlist, order summary |
| `/checkout` | Address and payment | Delivery address, payment method/provider or simulator, authoritative order quote, verification/retry states |
| `/orders` | Order history and details | Status, tracking, cancellation/return actions, invoice and tax breakdown |
| `/account` | Account workspace | Profile/security, saved addresses, notifications and support tickets |
| `/admin` | Store operations | Overview, products/inventory, inventory audit, categories, coupons, orders, returns, reviews, tickets and user accounts |

The navbar, search suggestions, cart drawer, footer, product card, star rating and toast feedback are shared components and must follow the same visual system.

## Layout and interaction rules

- Storefront: keep the global header compact; product discovery appears early. Category selection is not duplicated in global and page navigation. Make active filters, result counts and sort order visible. Use two columns at narrow phone widths when product cards remain legible; collapse controls without horizontal page overflow.
- Product detail: preserve the image/price/availability/purchase hierarchy. Gallery controls remain keyboard operable, unavailable imagery has an intentional fallback, and no-review states must not imply a rating.
- Cart and checkout: keep item review, server quote, tax/shipping/discount breakdown and primary action easy to reach. Mobile actions remain usable without obscuring fields or totals. Demo payment outcomes are clearly marked as test-only and kept out of the primary path.
- Account/orders: group related identity, security, address, support and purchase tasks. Keep status, timeline, tracking and invoice actions scannable. Translate enum values into human-readable labels.
- Admin: use persistent operations navigation, truthful period-aware metrics, operational queues and data tables. Every existing management operation is reachable. Display API-provided values and data availability as supplied; use “Not tracked” where a metric is unavailable. Do not add synthetic trends or infer business impact from incomplete data.
- Every async control has loading/busy feedback; every loaded view has useful empty and error/retry states. Place validation messages beside their fields and announce material updates with appropriate live regions.
- Use semantic landmarks and native controls, visible keyboard focus, labels/accessible names, meaningful alt text, 44px practical touch targets and `prefers-reduced-motion` support.

## Data and business rules

The backend/service response is authoritative for product prices, tax, shipping, discounts, order totals, analytics, payment status, inventory and eligibility. Keep those values intact and do not compute business totals in templates. Existing UI-specific quantity limits or progress may be shown only when they remain tied to the current service/policy rule. Visual chart normalization must not replace or alter the displayed source values.

## Review gate

Before accepting an area, review every component state at desktop and mobile widths, keyboard interaction and focus, loading/empty/error/success behavior, copy and data truthfulness, and consistency with shared tokens. Record every file changed and every surface intentionally left alone. A build or automated/manual accessibility result must only be reported when actually obtained.
