# UI/UX redesign brief

## Product direction

Give the existing Angular marketplace a coherent, original identity. Keep familiar shopping conventions (search, category discovery, product cards, cart, checkout) while avoiding Amazon-specific brand cues, Prime claims, and copied page chrome. Make the customer storefront feel editorial and product-led; make the admin console feel like an operations workspace for running a retail business.

## Reference direction selected

Reference review favored a warm, product-led storefront with a concise editorial introduction, real product imagery, clear category entry points, and a dependable product grid. The selected brand direction pairs forest green, warm ivory, and restrained clay accents; it avoids the generic violet/glass dashboard look and avoids copying Amazon’s navy/yellow chrome. Product cards should let imagery lead, with restrained surfaces and a clear title/price/action hierarchy. For administration, it favored a persistent work-area navigation, a small set of truthful store-wide metrics, and operational order/inventory lists. Pinterest’s `Web Design` board is a mood reference for contemporary color and identity variety; its masonry/feed layout is not a fit for transactional browsing. The implementation should adapt these patterns to this app’s real catalog and available API data rather than reproduce a pin or vendor dashboard.

The UI UX Pro Max design-system generator returned a generic testimonials-led landing pattern and a dark dashboard palette for the broad initial queries. Those recommendations do not fit this multi-category transactional marketplace or the actual admin data, so they were rejected. The narrower product query supports a product-led e-commerce catalog; the admin query supports an app shell with sidebar and operational data. No testimonial carousel, synthetic sales trend, dark-theme switch, or fake delivery promise is being added.

Reference links reviewed: [Pinterest web design board](https://www.pinterest.com/tributarydesign/web-design/), [Shops.Gallery ecommerce examples](https://shops.gallery/), [GoodCart store screenshots](https://www.goodcart.design/), and [Pipe17 order operations dashboard](https://pipe17.com/compare/ipaas/).

## UI skills reviewed and applied

- Installed and consulted [UI UX Pro Max](https://github.com/nextlevelbuilder/ui-ux-pro-max-skill) for design-system guidance and [Anthropic Frontend Design](https://github.com/anthropics/skills/tree/main/skills/frontend-design) for implementation craft. Repository popularity was used to discover maintained skills, not as a substitute for product-specific design judgment.
- Kept the practical guidance: consistent tokens, accessible contrast and focus states, responsive layouts, clear hierarchy, and restrained use of decoration. Rejected generic testimonial-led hero patterns and dark glass dashboards because they do not fit this app's catalog and operational data.

## Shared visual system

- Use a warm ivory page canvas, white surfaces, deep ink text, muted slate secondary text, and a restrained evergreen/teal brand accent. Reserve terracotta/amber for warnings and destructive states.
- Typography: readable sans-serif, clear page title / section title / body / metadata hierarchy; avoid making every label a tiny all-caps eyebrow.
- Use the e-commerce focused Rubik heading + Nunito Sans body pairing as the selected display/body system; keep body copy comfortable and limit decorative type to the hero.
- Use the existing 4/8px spacing rhythm, restrained borders, purposeful shadows, and consistent corner radii. No decorative gradients as a substitute for hierarchy.
- Interactive controls should have visible hover/focus/disabled states, semantic HTML, keyboard operation, and at least 44px touch targets where practical. Honor reduced motion and small viewport widths.
- Use only data and claims already supported by the current API; no invented sales trends, delivery promises, or review scores.

## Screen priorities

- Storefront: reduce hero height, remove duplicated category navigation, bring product discovery above the fold, make filters compact on mobile, clarify result count/sort, and distinguish empty reviews from ratings.
- Admin: replace generic equal-weight cards and horizontal demo tabs with a business overview and persistent operations navigation, clearer order/inventory queues, sensible data density, and mobile-safe tables/actions. Label all-time metrics honestly.
- Account/purchase: align page hierarchy and selected states; keep cart/order review visible; make checkout summary and primary action reachable on mobile; use payment-specific CTA wording.

## Engineering constraints

- Preserve routes, component inputs/outputs, API/service contracts, business logic, and role-based access behavior.
- No global stylesheet or navbar edits in area-owned components. Root owns shared design tokens and global navigation/footer; area owners consume the token names below.
- Do not add dependencies or alter backend code for this visual pass.

## Ownership and shared token contract

- Storefront owner: `home` and `product-detail` component template/styles/TS only.
- Admin owner: `admin/dashboard` component template/styles/TS only.
- Account owner: `cart`, `checkout`, `orders`, and `profile` component template/styles/TS only.
- Integration owner: `frontend/src/styles.scss`, shared navbar/footer, this brief, builds and screenshot review.

Use these shared custom properties (root will define them): `--brand-ink`, `--brand-accent`, `--brand-accent-strong`, `--brand-canvas`, `--brand-surface`, `--brand-surface-muted`, `--brand-text`, `--brand-text-muted`, `--brand-border`, `--brand-positive`, `--brand-warning`, `--brand-danger`, `--space-1` through `--space-12`, `--radius-sm/md/lg`, `--shadow-card`, `--shadow-raised`, and `--focus-ring`.
