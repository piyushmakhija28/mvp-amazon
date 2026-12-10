# Marketlane Feature Gap Audit

**Reviewed:** 2026-12-10  
**Scope:** Existing Angular storefront, Spring Boot API, admin portal, and documented commerce flows. This is an implementation gap list, not a promise that every enterprise feature is required for the current MVP.

## Already implemented

- Customer signup/login with email OTP verification, refresh-token rotation, account/profile settings, saved addresses, wishlist, and order history.
- Catalog search/autocomplete, category and price/rating/availability filters, sorting, pagination, product details, and purchase-verified product reviews.
- Anonymous cart persistence and merge, authenticated cart, stock reservations, checkout, UPI/card/net-banking/COD flows, optional Razorpay integration, payment webhooks, retry/reconciliation records, cancellation, and GST invoices.
- Admin product/order/user operations, category assignment from the seeded catalog (categories are read-only), stock warnings, COD collection audit, period revenue/order/customer analytics, order-status breakdown, and top-selling products.
- Responsive Angular routes, product cards, profile/cart/checkout/order screens, and a guarded admin workspace.

The catalog minimum-discount filter is implemented across the backend query/API and storefront filter state. Final full H2/PostgreSQL reruns are in progress before marking its cross-database verification complete.

## Confirmed functional gaps

| Priority | Gap | Current behavior | Complete workflow needed |
| --- | --- | --- | --- |
| P0 | Returns and exchanges | Customer cancellation is limited to eligible pre-shipment orders. Delivered items have no return-request flow; exchange requests and a return inspection/restock lifecycle are absent. | Customer eligibility window/reason request, admin approve/decline, receipt/inspection, item-level refund or exchange, restock decision, immutable timeline, idempotent payment action, and email/status updates. |
| P0 | Promotions and discount codes | Product list prices can show MRP/discount and shoppers can filter by minimum discount, but there is no redeemable coupon or automatic promotion applied by the server during cart/checkout. | Admin-managed active dates, eligibility, minimum subtotal, product/category scope, usage limits, stacking rules, and server-authoritative quote/checkout validation. |
| P0 | Shipment/tracking details | Admin can manually transition an order to shipped/delivered; there is no carrier, tracking number, shipment event, or customer tracking link. | Record carrier/tracking URL and timestamps, validate transitions, show shipment events to the owner, and handle partial fulfillment if line-level shipping is introduced. |
| P0 | Inventory change audit | Checkout reservations protect concurrent sales, but normal stock changes are made through product editing. There is no reason-coded stock-adjustment history, receiving workflow, supplier, or purchase order. | Admin adjustment with reason and actor, immutable before/after ledger, low-stock history, and a separate receiving workflow before adding supplier purchase orders. |
| P1 | Category administration | Products can be assigned to seeded categories, but admins cannot create, rename, reorder, archive, or edit category imagery/content. | Admin category CRUD with slug uniqueness, product reassignment/archive rules, and storefront cache refresh. |
| P1 | Product variants and structured attributes | A product is a single SKU/stock unit with generic description and category. Size/color/material/specification filters and variant inventory are not modeled. | Variant SKU, price/stock, image and selectable attributes; category-specific filters; parent/variant order-line snapshots and per-variant inventory reservations. |
| P1 | Store analytics depth | Period sales, orders, status counts, active customers, and top products are available. Conversion tracking is explicitly unavailable because storefront sessions and attribution events are not recorded. AOV, refunds/net sales, fulfillment time, repeat purchase, and abandoned cart reports are not exposed. | Consent-aware session/event collection, attribution rules, refund-adjusted net sales, accurate denominator definitions, report drill-downs, and retention/privacy policy. |
| P1 | Reporting/export | Admin tables are paginated in-app; CSV export and saved report views are absent. | Permission-checked exports with filters, stable column definitions, bounded/asynchronous large exports, and audit logs. |
| P1 | Customer operations | Admin can list users and change roles/enabled state, but has no customer order profile, support case, communication history, or dynamic customer segments. | Privacy-scoped customer detail, support/contact case, opt-in communication preferences, and rule-based segments before marketing automation. |
| P1 | Review moderation | Customers can create, edit, and delete purchase-verified reviews, but admins have no moderation queue or hide/restore action for abuse, policy violations, or reported content. | Report/review queue, reasoned moderation decisions, audit trail, and clear customer-facing review state. |
| P1 | Commerce notifications | Email OTP delivery is implemented, but order confirmation, shipment/delivery updates, return decisions, and refund completion are not a complete customer notification workflow. | Transactional event/outbox notifications with retry, deduplication, preference/legal handling, and delivery status visibility. |
| P1 | Search relevance | Suggestions and case-insensitive catalog search exist; the backend currently uses leading-wildcard matching and does not provide synonym/typo relevance or a scalable full-text strategy. | Search analytics, synonym/typo handling, relevance scoring, safe index-backed queries, and measured latency under realistic catalog size. |
| P1 | Catalog discovery controls | Storefront supports category, price, rating, stock, discount, and basic sorts. It lacks a brand filter and best-selling sort, and product color/size facets are impossible without variants. | Add brand and sales-rank filters/sorts where catalog data supports them; add attribute facets after variants are modeled. |
| P2 | Store merchandising controls | The home page uses live categories and product images; there is no admin-managed banner, collection/featured placement, or category image/content editor. | CMS-like, validated placements with scheduled publication, preview, accessible alt text, and safe image handling. |
| P2 | Multi-location operations | Inventory is a single product-level stock quantity; there are no warehouses, transfers, or location-aware fulfillment. | Only needed if the business operates multiple stock locations; then add location balances, transfers, reservation rules, and location-based availability. |

## Recommended sequence

1. Finish full H2 and fresh-PostgreSQL verification of the discount filter and latest analytics changes.
2. Implement shipment/tracking plus customer order notifications so shipped/delivered statuses have real customer-visible events.
3. Add category administration, then a return request/admin processing state machine with item-level quantity/refund/restock rules. Test retries, partial returns, over-refund, duplicate webhooks, and already-cancelled/refunded lines on both database engines.
4. Add server-authoritative promotions and a checkout quote; never calculate payable discounts only in Angular.
5. Add reason-coded inventory adjustments with concurrency protection and audit trail; then supplier receiving/purchase orders if needed.
6. Add product variants and structured attributes before promising apparel-style size/color filtering; add brand filter and best-selling sort to the current catalog.
7. Add review moderation and customer support workflows; then consent-aware session analytics, exports, and customer segmentation.

## Research references

- [Shopify Analytics](https://help.shopify.com/en/manual/reports-and-analytics/shopify-reports) describes dashboards and deeper reports for visitor activity, web performance, transactions, and merchandising.
- [Shopify returns and exchanges](https://help.shopify.com/en/manual/fulfillment/managing-orders/returns) covers requests, refunds, exchanges, shipping/inspection, and self-serve return rules.
- [Shopify inventory adjustments](https://help.shopify.com/en/manual/inventory-and-locations/adjusting-inventory) records who changed stock, when, and why; [inventory transfers](https://help.shopify.com/en/manual/inventory-and-locations/inventory-transfers) covers supplier/location movement and receipt.
- [Baymard product-list filtering research](https://baymard.com/research/ecommerce-product-lists) highlights price, rating, color, size, and brand filters, with category-dependent relevance and combined filter behavior.

These are comparison points for common commerce workflows, not a requirement to clone another product's feature set. Multi-location, exchanges, marketing automation, and other features should be adopted only when Marketlane's actual operating model needs them.
