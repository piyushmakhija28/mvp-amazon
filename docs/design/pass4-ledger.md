# Pass 4 ledger

- [x] P00 Baseline and environment probe — Node v26.15.0; Java 25.0.5.1; Maven 3.9.9. Build passed (existing style warnings); ui:lint passed (117 files); unit tests passed (56); fixture e2e passed (4). Live suite not run: backend not verified. Opened docs/design/screenshots/after/desktop-home.png and mobile-home.png; weakest: duplicate price slider and out-of-stock add control (P04).
- [x] P01 Safety net first — build passed (existing style warnings), ui:lint passed, unit tests 56 passed, fixture e2e 7 passed; live e2e not run (backend not verified). Opened after/desktop-checkout.png, mobile-checkout.png, desktop-auth.png, mobile-auth.png, desktop-admin-orders.png, mobile-admin-orders.png. Weakest: summary hidden before review; sign-in action says Continue (P02/P03).
- [x] P02 Checkout fixes — split stepper, summary and review first; P01 COD checkout passed after split. Build and UI lint passed, 68 unit tests and 23 fixture e2e passed. Opened after/{desktop,mobile}-checkout.png and after/pass4-{desktop,mobile}-checkout-review.png. Weakest: coupon requires expanding the mobile summary; review action sits below the mobile viewport.
- [x] P03 Auth — build passed (style warnings), UI lint passed (118 files), 58 unit tests passed, fixture e2e passed (10). Live test selectors only updated for intended labels. Opened after/desktop-auth.png and mobile-auth.png, plus desktop-checkout.png and mobile-checkout.png. Weakest: large gap before mobile footer; demo controls occupy prominent space when enabled.
- [x] P04 Catalog and stock states — build passed (existing style warnings), ui:lint passed, unit tests 56 passed, fixture e2e 9 passed. Opened after/desktop-home.png, mobile-home.png, pass4-desktop-out-of-stock.png and pass4-mobile-out-of-stock.png. Weakest: mobile catalog stock state falls below first viewport; synthetic PDP image is visually plain.
- [x] P05 Admin overview polish — build passed with style warnings; UI lint passed (118 files); unit tests passed (58); fixture e2e passed (10). Opened after/{desktop,mobile}-admin-{overview,products,product-drawer,orders,categories,inventory-ledger,coupons,returns,reviews,support-tickets,customers}.png. Weakest: third mobile KPI leaves unused space; recent orders begins below the desktop viewport.
- [x] P06 Titles and meta — build passed (style warnings), UI lint passed (119 files), unit tests passed (59), fixture e2e passed (11), including title navigation. Opened after/{desktop,mobile}-{home,product-detail,auth,cart,checkout,orders,account}.png and admin overview captures. Weakest: checkout summary remains hidden before review (P02); orders tracking presentation remains dense (P07).
- [x] P07 Order deep link and timeline — build passed (style warnings), UI lint passed (122 files), unit tests passed (62), fixture e2e passed (14), including deep links, missing orders, notifications and insecure tracking URLs. Opened after/desktop-orders.png, mobile-orders.png, desktop-account.png and mobile-account.png. Weakest: order details require scrolling on mobile; payment date is unavailable when absent from the DTO.
- [x] P08 Admin product form — build passed (style warnings), UI lint passed (124 files), unit tests passed (64), fixture e2e passed (15), including HTTPS validation, edit payload, previews and fallback. Opened after/pass4-desktop-gallery.png, pass4-mobile-gallery.png, desktop-admin-product-drawer.png and mobile-admin-product-drawer.png. Weakest: long form needs vertical scrolling on mobile; preview fallback is necessarily generic.
- [x] P09 Style architecture, done honestly — build passed (style warnings), UI lint passed (140 files), unit tests passed (64), fixture e2e passed (17). Opened after/{desktop,mobile}-{home,cart-drawer,product-detail,product-reviews} and after/{desktop,mobile}-admin-{overview,products,product-drawer,orders,categories,inventory-ledger,coupons,returns,reviews,support-tickets,customers}.png. Weakest: mobile overview has unused KPI space; checkout summary remains hidden before review (P02).
- [x] P10 Stretch: admin facade seams — extracted pure status/chart helpers and route-provided products/orders stores; product mutations, status updates, shipment drafts and COD orchestration delegate to stores. Build and UI lint passed; 70 unit tests and 23 fixture e2e passed. Opened after/pass4-{desktop,mobile}-gallery.png and after/{desktop,mobile}-admin-orders.png. Weakest: mobile product drawer needs scrolling; mobile order cards are tall.
- [x] P11 Related products — user approved adding this endpoint to the maintained contract; full backend suite passed (375 tests), public bounded related endpoint, category/rating ordering and PDP row; backend ProductServicesImplUnitTest (10), ProductRepositoryIntegrationTest and related controller integration passed; build, UI lint, 68 unit tests and 19 fixture e2e passed. Opened after/pass4-desktop-related.png and pass4-mobile-related.png. Weakest: generic missing-image placeholder; long mobile category heading wraps.
- [x] P12 Admin orders CSV export — user approved adding this endpoint to the maintained contract; full backend suite passed (375 tests), streamed admin-only CSV, 5,000-row cap, formula escaping and status/search filtering; backend exporter unit tests and customer-403/admin-stream integration passed, build and UI lint passed, 68 unit tests and 21 fixture e2e passed. Opened after/pass4-desktop-export.png and pass4-mobile-export.png. Weakest: long mobile order cards; search only filters the current page on screen while CSV searches all matching orders.

## Baseline observations

- Requested `docs/prompts/12-codex-pass4-autopilot.md` is absent; the task text supplied in the request was available.
- `npm run build`: passed with existing component style budget warnings.
- `npm run ui:lint`: passed (117 files).
- `npm test -- --watch=false --browsers=ChromeHeadless`: passed (56 tests).
- `npm run e2e`: interrupted after two failures while a usable test server was unavailable; no passing result.
- Backend `mvn test -q`: started but completion not established.
- Screenshots and requested fixture-driven P01 journeys: not completed.
- BLOCKED: P13 Live backend verification — dev backend verified HTTP 200 and stopped after each run. Initial live run: 5 passed, 16 failed. User approved navigation-only edits, with all assertions retained; rerun: 5 passed, 15 failed, 1 timed out. Safe reporter found stale cart/bag heading, ambiguous Password labels and product table-cell selector, plus an inventory assertion failure. Live screenshots, traces and error contexts were removed or disabled to prevent secret exposure.

## Final backend gate

- Previous full `mvn -q test` failed because the two new routes were missing from the maintained contract. The user approved those two documentation entries; the contract test passed (6 tests) and the subsequent full backend suite passed (375 tests, 0 failures).

## Current-session verification

- Node v26.15.0 (installed but absent from PATH); Java 25.0.5.1; Maven 3.9.9.
- Baseline build passed with existing style-budget warnings; UI lint passed (117 files); headless unit tests passed (56); fixture e2e passed (9).
- P03 prior block was superseded by the selector-only exception; it was retried and verified.

