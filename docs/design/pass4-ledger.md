# Pass 4 ledger

- [x] P00 Baseline and environment probe — Node v26.15.0; Java 25.0.5.1; Maven 3.9.9. Build passed (existing style warnings); ui:lint passed (117 files); unit tests passed (56); fixture e2e passed (4). Live suite not run: backend not verified. Opened docs/design/screenshots/after/desktop-home.png and mobile-home.png; weakest: duplicate price slider and out-of-stock add control (P04).
- [x] P01 Safety net first — build passed (existing style warnings), ui:lint passed, unit tests 56 passed, fixture e2e 7 passed; live e2e not run (backend not verified). Opened after/desktop-checkout.png, mobile-checkout.png, desktop-auth.png, mobile-auth.png, desktop-admin-orders.png, mobile-admin-orders.png. Weakest: summary hidden before review; sign-in action says Continue (P02/P03).
- BLOCKED: P02 Checkout fixes — three failed verification attempts: two builds exceeded the 8 kB checkout style budget (263 bytes, then 2 bytes); third build passed at 7.97 kB, but ui:lint found three lines over 160 characters. Draft screenshots opened at 1440 and 390 showed duplicate edit controls and an overly wide Back to bag link. Draft reverted; checkout remains unchanged.
- BLOCKED: P03 Auth — required button labels conflict with unchanged live tests that select Continue and Create your Marketlane account; instructions prohibit editing existing live tests. Draft built, linted, unit tests 57 passed and fixture e2e 9 passed, but live compatibility cannot be preserved. Draft reverted. Opened desktop-auth.png and mobile-auth.png: password toggle was visually detached and demo controls wrapped on mobile.
- [x] P04 Catalog and stock states — build passed (existing style warnings), ui:lint passed, unit tests 56 passed, fixture e2e 9 passed. Opened after/desktop-home.png, mobile-home.png, pass4-desktop-out-of-stock.png and pass4-mobile-out-of-stock.png. Weakest: mobile catalog stock state falls below first viewport; synthetic PDP image is visually plain.
- [ ] P05 Admin overview polish
- [ ] P06 Titles and meta
- [ ] P07 Order deep link and timeline
- [ ] P08 Admin product form
- [ ] P09 Style architecture, done honestly
- [ ] P10 Stretch: admin facade seams
- [ ] P11 Related products
- [ ] P12 Admin orders CSV export

## Baseline observations

- Requested `docs/prompts/12-codex-pass4-autopilot.md` is absent; the task text supplied in the request was available.
- `npm run build`: passed with existing component style budget warnings.
- `npm run ui:lint`: passed (117 files).
- `npm test -- --watch=false --browsers=ChromeHeadless`: passed (56 tests).
- `npm run e2e`: interrupted after two failures while a usable test server was unavailable; no passing result.
- Backend `mvn test -q`: started but completion not established.
- Screenshots and requested fixture-driven P01 journeys: not completed.
