# Marketlane UI/UX Redesign — Codex Task

Drop this file at `docs/prompts/09-codex-ui-redesign.md`, then tell Codex: *"Read docs/prompts/09-codex-ui-redesign.md fully and execute it. Do not stop until the Definition of Done is met."*

---

## 0. Situation

You are the lead frontend engineer + product designer on **Marketlane** (Angular 20 standalone + Signals + SCSS, Spring Boot backend). Backend, APIs and business logic are done and correct. **The UI/UX is bad and is the only thing being fixed.**

The owner's verdict on the current UI: it looks like an unfinished admin template: cramped Amazon-style two-line nav labels, every section wrapped in an identical card, tiny kicker labels on every heading, text-heavy screens, admin as one giant tab page, `◇` characters as fallback icons. Judge it yourself by running it — do not trust this description.

**The target:** a modern, polished commerce SaaS. Think Linear / Stripe Dashboard / Shopify admin quality for the admin side, and a clean Shopify-Dawn / Apple Store-level storefront for customers. Confident, spacious, fast-feeling, obviously designed by a person with taste.

`docs/prompts/08-*.md` and its gate/matrix process are **superseded by this file**. Keep only the preservation rules in `docs/ui-ux-redesign-brief.md` (section "Preservation and math rules"). Skip the paperwork: no matrices, no gate reports.

## 1. Hard rules

1. **Do not touch** `backend/`, DTOs, services' HTTP calls, guards, route guards, form validation rules, or any business calculation. Prices, tax, shipping, discounts, totals, stock caps, payment state are displayed exactly as the API returns them.
2. **No business numbers in templates.** Example of an existing violation: the free-delivery threshold `499` is hardcoded in `navbar.component.html`. Source it from existing data/config if the API exposes it; otherwise move it to one named constant in a TS file and flag it in your final report.
3. **No fake content:** no invented reviews, stats, trends, testimonials, or chart data. Empty data → designed empty state.
4. **Stack:** stay on Angular + SCSS. **Do not install Tailwind, Bootstrap, Material, PrimeNG or any UI kit.** Reason: it would fight the existing token system and create a huge unreviewable diff. Charts = hand-written SVG. Icons = one shared inline-SVG `IconComponent` (no emoji, no `◇`, no unicode glyph icons).
5. **Templates as reference only.** You may study free Angular admin templates for layout patterns (TailAdmin Angular, Angular-Tailwind, CoreUI Angular, ng-matero). Re-implement the patterns in this repo's SCSS tokens. Never paste template code without checking its license, and never copy a template's branding.
6. Keep every existing route working. You may add admin child routes (see 4.2) as long as `/admin` still lands on the overview and the Playwright e2e specs are updated to match.

## 2. How you must work (this is the part that matters)

You cannot judge UI from code. **You must look at it.**

1. Run the app (`backend`: `mvn spring-boot:run`, `frontend`: `npm ci && npm start`). If Java 25 or the backend is unavailable in your environment, use Playwright `page.route()` fixtures built from the DTOs in `frontend/src/app/dto/` so every screen renders with realistic data. Put fixtures in `frontend/e2e/fixtures/`.
2. Write `frontend/e2e/screenshots.spec.ts`: visits every route (customer + admin, every admin section) at **1440×900** and **390×844**, saves PNGs to `docs/design/screenshots/before/` first, later `after/`.
3. **Open the screenshots with your image-viewing ability and critique them** against Section 4 before and after each phase. Fix what looks wrong. "Build passes" is not "looks good".
4. Work in phases (Section 5). After each phase: `npm run build` passes, screenshots retaken, one git commit.
5. If you can run parallel workers, split by file ownership (shell+tokens / storefront / account+checkout / admin). One owner per file. If not, go sequentially. Never leave two agents on the same file.

## 3. Design system (change `styles.scss` tokens, not per-component hacks)

- **Keep** the existing cobalt/ink/canvas palette. It is fine. Add what's missing: a proper neutral scale (50–900), semantic status colors with soft backgrounds (success/warning/danger/info), and a dark ink sidebar for admin.
- **Type:** `Plus Jakarta Sans` for headings, `Inter` for UI/body (both already loaded in `index.html`; set `--font-display` accordingly). Scale: 12/14/16/20/24/32/44. Body 16px on storefront, 14px in admin tables.
- **Spacing:** 4/8 grid. Storefront sections breathe (64–96px vertical rhythm). Admin is denser (16–24px).
- **Radii:** 8px controls, 12px cards, 16px large surfaces, pill only for chips/badges.
- **Elevation:** borders first, shadows only for overlays (menus, drawers, modals). Do not put every region in a card. Use whitespace and dividers.
- **Motion:** 150–200ms for hover/press/drawer/expand, nothing on page load, honor `prefers-reduced-motion`.
- **Shared components to build/replace:** `IconComponent`, `ButtonComponent`-style classes (primary/secondary/ghost/danger, sizes, loading state), `BadgeComponent` (status), `EmptyStateComponent`, `SkeletonComponent`, `PageHeaderComponent`, `DataTable` styles (sticky header, hover, row actions menu, responsive-to-cards on mobile), `DrawerComponent`, `ConfirmDialog`, form field styles (label, hint, error, focus ring).
- Remove: the all-caps kicker above every heading, the announcement bar, two-line `nav-line-1/nav-line-2` labels, `◇` fallbacks (use a neutral image placeholder with the icon component).

## 4. Screen targets

### 4.1 Storefront (customer)

- **Header:** one clean row: logo · wide rounded search with suggestions · icon buttons (Account, Wishlist, Bag with count badge). Below it a slim category link row. Sticky, subtle bottom border. Account becomes a dropdown (Orders, Account, Admin if admin, Sign out). Mobile: logo, search icon, bag, hamburger drawer.
- **Home:** compact product-led hero (headline + search/browse CTA + 3–4 real catalog images in a tidy bento), horizontal category rail with real category images, then the catalog.
- **Catalog:** desktop = sticky left filter sidebar + product grid (4 cols ≥1280, 3 ≥1024, 2 below); mobile = filter bottom-sheet + sort select. Active filters shown as removable chips above the grid. Pagination at the bottom. Skeletons while loading.
- **Product card:** 1:1 image on a neutral surface (object-fit: contain, never distort), wishlist icon top-right, title (2 lines max), compact rating, bold price, stock state, add-to-bag button (always visible on touch, on hover/focus on desktop).
- **Product detail:** two columns: gallery (thumbnails + large image) left; sticky buy box right (title, rating, price, stock, quantity, Add to bag, Buy now, wishlist). Details / Reviews below as tabs or clean sections. Reviews: summary + list + form.
- **Cart:** line items left, sticky order summary right. Cart drawer: same visual language.
- **Checkout:** visible step indicator (Address → Delivery → Payment → Review), sticky summary, inline validation, clear payment/OTP states.
- **Auth:** centered, minimal, one column, clear tab/switch between sign in, register, reset, OTP.
- **Orders:** list rows with status badge, date, total, thumbnails; detail with timeline, invoice, return actions.
- **Account:** left nav (Profile, Addresses, Support tickets, Wishlist), content right.
- **Footer:** compact, real links only.

### 4.2 Admin (operations console)

- **Shell:** fixed dark-ink left sidebar, grouped: *Overview* · *Catalog* (Products, Categories, Inventory ledger) · *Sales* (Orders, Returns, Coupons) · *Customers* (Users, Reviews, Support tickets). Collapsible to icons; mobile = drawer. Top bar: breadcrumb, page title, "Open storefront", user menu. Split the 922-line `admin.component.html` into one standalone component per section under `components/admin/`, routed as `/admin` (overview) and `/admin/:section`, all behind the existing `adminGuard`. Keep all existing admin actions, services and signals.
- **Overview:** KPI row (4 cards: value, period label, delta only if the API gives a baseline), revenue chart (SVG; bar height formula in `docs/prompts/08`, Gate 4), order-status breakdown, "Needs attention" queue (low stock, pending returns, open tickets) with links into the section, recent orders table. No metric the API doesn't supply; say "Not tracked" plainly.
- **List pages (products, orders, users, returns, reviews, tickets, ledger):** page header with primary action · toolbar (search, filters, sort) · data table (sticky header, status badges, row action menu, pagination) · **create/edit in a right-side drawer**, not inline above the table · confirm dialog for destructive actions · skeleton, empty, error+retry states.
- **Mobile admin:** tables collapse to stacked cards showing the 3–4 key fields plus an actions menu. No horizontal page scroll.

## 5. Phases

1. **Baseline:** run app, `before` screenshots, list top 10 visual problems you actually see.
2. **Foundation:** tokens, `IconComponent`, buttons, badges, forms, table, drawer, empty/skeleton, app shell for storefront and admin.
3. **Storefront:** header/footer, home/catalog, product card, product detail.
4. **Buying flow:** cart + drawer, checkout, auth, orders, account.
5. **Admin:** shell + overview, then each section.
6. **Polish and QA:** after screenshots for all routes at both widths, fix spacing/contrast/overflow, keyboard focus, reduced motion, console errors.

## 6. Definition of Done

- Every route and every admin section redesigned, none left in the old style.
- `npm run build` and unit tests pass; Playwright e2e passes (updated for new selectors/routes).
- `after` screenshots exist for all routes at 1440 and 390 widths; no horizontal overflow, no clipped text, no overlapping elements.
- Contrast: text ≥ 4.5:1, large text and UI borders ≥ 3:1. Touch targets ≥ 44px. Visible focus everywhere. Full keyboard operation of header, drawers, dialogs, tables.
- Every async surface has loading, empty, error+retry, success, disabled states.
- No emoji or glyph icons, no hardcoded business numbers, no leftover legacy CSS or dead styles.

## 7. Final report (keep it short)

1. Before/after screenshot folders. 2. Files changed, grouped by phase. 3. Any business value you found hardcoded in a template and where you moved it. 4. Anything you could not do and why.
