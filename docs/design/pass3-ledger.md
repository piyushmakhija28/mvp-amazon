# Pass 3 ledger

- [x] T1 Real stepper — Proof: Angular build passed; `ui:lint` passed (114 source files); fixture screenshots opened: `docs/design/screenshots/after/desktop-checkout.png`, `mobile-checkout.png`. Critic: primary action yes; no horizontal overflow at 390px. Weakest remaining: intro copy is generic; textarea resize affordance is browser native; later steps need their own screenshot review.
- [x] T2 Summary polish — Proof: Angular build passed; `ui:lint` passed (114 source files); screenshots opened: `docs/design/screenshots/after/desktop-cart.png`, `mobile-cart.png`, `desktop-orders.png`, `mobile-orders.png`, `desktop-checkout.png`, `mobile-checkout.png`. Critic: main totals are clear; mobile screenshots have no horizontal overflow. Weakest remaining: saved-items copy still says “Wishlist”; order details list tax lines separately.
- [x] T3 One container — Proof: Angular build passed; `ui:lint` passed (114 source files); fixture E2E screenshot run passed (1440, 1920, 390); opened `docs/design/screenshots/after/desktop-home.png` and `wide-home.png`. Logo/content left edges align at 1440 and 1920; 390 has no horizontal overflow. Weakest remaining: home rail still occupies space (T4); category nav wraps on narrow widths; visible star treatment remains outline (T5).
- [x] T4 One category UI — Proof: Angular build passed; `ui:lint` passed (114 files); screenshot fixture E2E passed at 1440×900 and 390×844; opened `docs/design/screenshots/after/desktop-home.png`, `mobile-home.png`. Critic: primary catalog is clear; spacing aligned; no 390px overflow. Weakest: rating stars remain hollow (T5); product cards lack reserved empty rating rows (T6).
- [x] T5 Real rating star — Proof: Angular build passed; `ui:lint` passed; screenshot fixture tests passed at 1440×900 and 390×844; opened `docs/design/screenshots/after/desktop-home.png`, `mobile-home.png`. Rated products show one filled amber star and value/count; no 390px overflow. Weakest: unrated cards have no reserved row yet (T6); card heights differ; Add controls still rely on hover/visibility on desktop.
- [x] T6 Even cards — Proof: Angular build passed; `ui:lint` passed; fixture screenshot tests passed at 1440×900 and 390×844; opened `docs/design/screenshots/after/desktop-home.png`, `mobile-home.png`. Rating rows show “New” for unreviewed items, status space is reserved, and Add controls align. No mobile horizontal overflow. Weakest: second row continues below viewport; unavailable Add stays visible but disabled; heart controls are still wishlist vocabulary (T8).
- [x] T7 PDP spacing — Proof: Angular build passed; `ui:lint` passed; fixture screenshot tests passed at 1440×900 and 390×844; opened `docs/design/screenshots/after/desktop-product-detail.png`, `mobile-product-detail.png`. 24px top spacing and 48px column gap visible; duplicate image values remain deduplicated and thumbnail row appears for 2 images. No mobile horizontal overflow. Weakest: breadcrumb text wraps if category names grow; mobile thumbnails sit below image; gallery thumbnails are small.
- [x] T8 One vocabulary — Proof: Angular build passed; `ui:lint` passed; 56/56 unit tests passed; fixture E2E screenshot tests passed at 1440×900 and 390×844; opened `desktop/mobile-cart`, `desktop/mobile-checkout`, and `desktop/mobile-product-detail` screenshots in `docs/design/screenshots/after/`. Bag labels and Saved items empty state verified, loading content uses skeletons, no 390px horizontal overflow. Weakest: saved-items icon is visually small; empty-state CTA is low on a desktop page; checkbox/toggle aria names in older screens still need an audit.
- [x] T9 One control style — Proof: Angular build passed; `ui:lint` passed (114 files); fixture screenshot E2E passed at 1440×900 and 390×844; opened `desktop/mobile-home.png`, `desktop/mobile-admin-products.png`, and `desktop-checkout.png` in `docs/design/screenshots/after/`. Sort, Show, payment selects and text controls share 40px height, 8px radius, focus styling, and custom chevron; mobile has no horizontal overflow. Weakest: Products Show filter occupies its own wide row; CTA toolbars need alignment work (T15/T16); textarea is intentionally compact.
- [x] T10 Unique icons — Proof: Angular build passed; `ui:lint` passed; screenshot fixture E2E passed at 1440×900 and 390×844; opened `docs/design/screenshots/after/desktop/mobile-admin-overview.png` and `desktop/mobile-admin-categories.png`. Categories now has the layers glyph; Overview retains layout-dashboard; 390px view has no horizontal overflow. Weakest: overview still has a duplicated heading/group label (T11); rate chart contains an orphan delta (T12); category table actions need the T16 toolbar patterns.
- [x] T11 Kill the “Overview ×4” — Proof: Angular build passed; `ui:lint` passed; fixture screenshot E2E passed at 1440×900 and 390×844; opened `desktop/mobile-admin-overview.png`. The Overview group label is gone; top-level breadcrumb is hidden; open collapse button shows chevron-left + Collapse. No mobile horizontal overflow. Weakest: overview still has a conversion tile (T12); mobile admin toolbar has crowded controls; nested breadcrumbs need a route-level detail view that current routes do not expose.
- [x] T12 Honest KPIs — Proof: Angular build passed (existing component stylesheet budget warnings); `ui:lint` passed (114 files); 56/56 unit tests passed; fixture screenshot E2E passed at 1440×900 and 390×844; opened `docs/design/screenshots/after/desktop-admin-overview.png` and `mobile-admin-overview.png`. KPI and chart deltas name the prior selected range, null comparisons render no delta, and unsupported conversion KPI/panel are removed. Critic: clear KPI hierarchy and labeled chart total/delta; no visible clipping or 390px page overflow. Weakest: mobile chart header wraps across several items; period filter plus dates consume vertical space on mobile.
- [ ] T13 Status badges everywhere
- [ ] T14 Overview layout
- [ ] T15 Products table
- [ ] T16 Same treatment everywhere
- [ ] T17 Type the sections
- [ ] T18 Split admin workspace service
- [ ] T19 Kill the .global.scss files
- [ ] T20 Profile component
- [ ] T21 Extend ui:lint
- [ ] T22 Final screenshots + report










