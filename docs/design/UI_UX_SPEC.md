# UI/UX Specification â€” Amazon MVP E-Commerce Platform

**Version:** 1.0.0  
**Target Stack:** Angular 20.3+ Standalone SPA (Signals)  
**Design Tokens Source:** [`design-tokens.json`](./design-tokens.json)  
**Accessibility Target:** WCAG 2.1 Level AA  

## 0. Implementation Update — 2026-12-10

The current implementation adds keyboard-operable auth tabs and OTP dialogs, explicit loading/error/retry/empty states across account, order, catalog, cart, checkout, and admin views, and payment/address validation feedback. Search state follows URL query parameters; cart quantity controls respect available stock, and checkout blocks unavailable items. The admin dashboard opens on a business overview with separate Overview, Products, Orders, and User Accounts tabs. Razorpay mode is fetched from the backend; hosted payment details stay in Razorpay Checkout, while simulator mode asks only for minimal test references.

Shared styles use a 16px body base and honor `prefers-reduced-motion`; interactive controls are sized for touch and keyboard use. The current Angular production build and **46/46 Jasmine specs** pass, and **14/14 isolated-H2 Playwright flows** pass. This is implementation and automated-test evidence, not a completed manual WCAG conformance audit; run keyboard, screen-reader, zoom, mobile, and contrast checks before making a conformance claim.

---

## 1. Design System Architecture & CSS Custom Properties

All UI styling in `frontend/` MUST consume CSS custom properties derived from `design-tokens.json` (defined in `src/styles/_tokens.scss`). Hardcoded hex values in component stylesheets are prohibited.

```scss
:root {
  /* Brand & Navigation */
  --color-nav-primary: #131921;
  --color-nav-secondary: #232F3E;
  --color-footer-deep: #131A22;
  --color-cta-primary: #FF9900;
  --color-cta-primary-hover: #E88B00;
  --color-highlight: #FEBD69;
  --color-cta-yellow: #FFD814;
  --color-cta-yellow-hover: #F7CA00;
  --color-cta-buy-now: #FFA41C;
  --color-cta-buy-now-hover: #FA8900;

  /* Surfaces */
  --color-surface-page: #EAEDED;
  --color-surface-card: #FFFFFF;
  --color-surface-subtle: #F7F8F8;
  --color-surface-hover: #F0F2F2;

  /* Text & Borders */
  --color-text-primary: #0F1111;
  --color-text-secondary: #565959;
  --color-text-inverse: #FFFFFF;
  --color-text-link: #007185;
  --color-text-link-hover: #C7511F;
  --color-text-price: #B12704;
  --color-border-default: #D5D9D9;
  --color-border-strong: #888C8C;

  /* Semantic */
  --color-success: #067D62;
  --color-success-bg: #E6F4F1;
  --color-warning: #C45500;
  --color-warning-bg: #FFF4E5;
  --color-error: #CC0C39;
  --color-error-bg: #FDE8EC;
  --color-info: #007185;
  --color-info-bg: #E8F4F6;

  /* Spacing & Radii */
  --space-1: 4px;
  --space-2: 8px;
  --space-3: 12px;
  --space-4: 16px;
  --space-6: 24px;
  --space-8: 32px;
  --radius-sm: 4px;
  --radius-md: 8px;
  --radius-lg: 12px;
  --radius-pill: 9999px;
}
```

---

## 2. Color Palette & WCAG 2.1 AA Contrast Matrix

WCAG 2.1 AA requires a minimum contrast ratio of **4.5:1** for normal text (`< 18pt`) and **3.0:1** for large text (`>= 18pt` or `>= 14pt bold`) and UI components.

> **Important Accessibility Rule:** White text (`#FFFFFF`) on `#FF9900` (~2.1:1) or `#FFD814` (~1.4:1) **FAILS** WCAG AA. Therefore, all Orange, Amber, and Yellow buttons/badges MUST use `#0F1111` dark text.

| Foreground | Background | Usage | Contrast Ratio | WCAG AA Status |
| :--- | :--- | :--- | :--- | :--- |
| `#0F1111` (Primary Text) | `#FFFFFF` (Card) | Body copy, headings, product titles | **18.8:1** | Pass (AAA) |
| `#0F1111` (Primary Text) | `#EAEDED` (Page) | Page-level headings, breadcrumbs | **16.0:1** | Pass (AAA) |
| `#0F1111` (Primary Text) | `#FF9900` (Primary CTA) | Search button icon, primary CTA label | **9.0:1** | Pass (AAA) |
| `#0F1111` (Primary Text) | `#FEBD69` (Highlight) | Active search/highlight badges | **12.2:1** | Pass (AAA) |
| `#0F1111` (Primary Text) | `#FFD814` (Cart CTA) | "Add to Cart", "Proceed to Checkout" | **13.9:1** | Pass (AAA) |
| `#0F1111` (Primary Text) | `#FFA41C` (Buy Now) | "Buy Now", "Place Your Order" | **9.9:1** | Pass (AAA) |
| `#565959` (Secondary) | `#FFFFFF` (Card) | Captions, SKU, timestamps, reviews count | **7.0:1** | Pass (AAA) |
| `#565959` (Secondary) | `#EAEDED` (Page) | Footer/filter secondary labels | **5.9:1** | Pass (AA) |
| `#FFFFFF` (Inverse) | `#131921` (Nav Primary) | Top header links, cart count, logo | **17.4:1** | Pass (AAA) |
| `#FFFFFF` (Inverse) | `#232F3E` (Nav Secondary) | Category bar links, footer headings | **13.5:1** | Pass (AAA) |
| `#007185` (Link Teal) | `#FFFFFF` (Card) | Product links, "Save for Later", breadcrumbs | **5.5:1** | Pass (AA) |
| `#B12704` (Price Red) | `#FFFFFF` (Card) | Discounted price, savings amount | **6.4:1** | Pass (AA) |
| `#067D62` (Success) | `#FFFFFF` (Card) | "In Stock", "Delivered", "Payment Success" | **5.1:1** | Pass (AA) |
| `#CC0C39` (Error) | `#FFFFFF` (Card) | "Out of Stock", form validation, payment fail | **5.4:1** | Pass (AA) |

---

## 3. Typography, Spacing & Spatial Rhythm

### 3.1 Type Scale & Usage
- **Font Stack:** `'Inter', -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif`
- **Numeric Alignment:** All prices, quantities, GST tax breakdowns, and order totals MUST use `font-variant-numeric: tabular-nums;` so columns align vertically.
- **Line Length:** Product descriptions and review text are constrained to `65ch` max-width for optimal readability.

### 3.2 8pt Grid & Component Density
- **Micro-grid (`4px`):** Icon-to-label gaps (`4px`â€“`8px`), badge padding (`4px 8px`).
- **Base Grid (`8px`):** Card internal padding (`16px`â€“`24px`), grid gutters (`16px`), section vertical rhythm (`24px`â€“`32px`).
- **Touch Targets:** All interactive buttons, pagination controls, and mobile nav items MUST have a minimum clickable area of `44px Ã— 44px` on touch viewports (`< 768px`).

---

## 4. Responsive Breakpoints & Layout Grid

| Breakpoint | Width | Grid Columns | Container Max-Width | Key Layout Adaptations |
| :--- | :--- | :--- | :--- | :--- |
| `xs` (Mobile) | `360px â€“ 639px` | 4 cols (`12px` gap) | 100% (`12px` pad) | Single-column product cards; stacked header (logo + icons row 1, search bar row 2); bottom-sticky checkout CTA. |
| `sm` (Large Mobile) | `640px â€“ 767px` | 6 cols (`16px` gap) | 100% (`16px` pad) | 2-column product grid; horizontal scrollable category strip. |
| `md` (Tablet) | `768px â€“ 1023px` | 8 cols (`16px` gap) | 100% (`16px` pad) | 3-column product grid; collapsible filter drawer; 2-column PDP (Gallery + Buy Box). |
| `lg` (Desktop) | `1024px â€“ 1279px` | 12 cols (`16px` gap) | `1248px` | Persistent 240px left filter sidebar + 3/4-column catalog; full single-row Amazon header. |
| `xl` / `2xl` (Wide) | `1280px â€“ 1500px+` | 12 cols (`20px` gap) | `1500px` | 4/5-column catalog grid; 3-column PDP (Thumbnails/Gallery + Details + Buy Box). |

---

## 5. Accessibility (WCAG 2.1 AA) & ARIA Guidelines

1. **Landmarks & Skip Link:** Every page includes a visually hidden `"Skip to main content"` link (`<a href="#main-content" class="skip-link">`) that becomes visible on `:focus` with `#FEBD69` ring. Use `<header>`, `<nav aria-label="...">`, `<main id="main-content">`, `<aside>`, and `<footer>`.
2. **Focus Management:** Never remove `outline` without replacing it with `box-shadow: 0 0 0 3px rgba(254, 189, 105, 0.75)` and `border-color: #007185`.
3. **Live Regions:**
   - Cart badge updates announce via `aria-live="polite"` (e.g., `"3 items in cart"`).
   - Search result count updates announce via `aria-live="polite"`.
   - Payment Gateway OTP timer and transaction errors use `role="alert"` / `aria-live="assertive"`.
4. **Forms & Validation:** Every `<input>` and `<select>` has an explicit `<label for="...">`. Validation errors bind via `aria-invalid="true"` and `aria-describedby="error-id"`.
5. **Modals & Drawers (2FA OTP, Payment Gateway, Admin CRUD):** Must trap keyboard focus inside the dialog, close on `Escape` (unless payment is mid-flight), and return focus to the trigger element on close.

---

## 6. Component Inventory (Angular 20.3+ Standalone)

Aligned with `34-frontend-package-structure.md` (`src/app/shared/components/` and `src/app/features/`):

| Component | Location | Inputs / Signals | Outputs / Events | Key States & ARIA |
| :--- | :--- | :--- | :--- | :--- |
| `NavbarComponent` | `shared/components/navbar/` | `cartCount`, `wishlistCount`, `currentUser`, `categories` | `searchSubmit`, `categorySelect`, `logout` | Sticky `#131921` + `#232F3E`; `role="search"`, `aria-label="Cart, N items"`. |
| `ProductCardComponent` | `shared/components/product-card/` | `product: ProductDto`, `showQuickAdd` | `addToCart`, `toggleWishlist` | Hover elevation; In-stock/Out-of-stock badge; `aria-label` on star rating. |
| `RatingStarsComponent` | `shared/components/rating-stars/` | `rating: number`, `reviewCount: number`, `interactive: boolean` | `ratingChange` | `aria-label="4.5 out of 5 stars, 128 reviews"`. |
| `QuantityStepperComponent` | `shared/components/quantity-stepper/` | `quantity`, `min`, `max`, `disabled` | `quantityChange` | 44px touch targets on mobile; `aria-label="Quantity"`. |
| `OtpModalComponent` | `features/auth/components/otp-modal/` | `purpose: 'LOGIN_2FA' \| 'PAYMENT'`, `amount?: number` | `verifyOtp`, `simulateSuccess`, `simulateFail`, `cancel` | Focus-trapped modal; 6-digit numeric input; countdown timer. |
| `OrderTimelineComponent` | `features/orders/components/order-timeline/` | `status: OrderStatus`, `timestamps` | â€” | `role="list"` progress stepper (`PLACED` â†’ `CONFIRMED` â†’ `SHIPPED` â†’ `DELIVERED`). |
| `ToastContainerComponent` | `shared/components/toast/` | `toasts: Signal<Toast[]>` | `dismiss` | `z-index: 1080`, `aria-live="polite"`. |

---

## 7. Screen Wireframes & UX Flows

### 7.1 Home & Catalog (`/`, `/catalog`)
```text
+----------------------------------------------------------------------------------+
| [#131921] [amazon.mvp]  [Deliver to]  [All v | Search products...        | ðŸ”]   |
|                         [India 560001]                         [Wishlist] [Acc] [ðŸ›’ 3] |
+----------------------------------------------------------------------------------+
| [#232F3E] â˜° All  | Today's Deals | Electronics | Books | Fashion | Home | Admin  |
+----------------------------------------------------------------------------------+
| [#EAEDED]                                                                        |
|  +----------------------------------------------------------------------------+  |
|  | HERO BANNER (Gradient #232F3E -> #EAEDED)                                  |  |
|  | "Mega Electronics & Home Sale"       [Shop Now (#FF9900)]                  |  |
|  +----------------------------------------------------------------------------+  |
|                                                                                  |
|  +------------------+  +------------------------------------------------------+  |
|  | FILTERS (240px)  |  | Results: 1-12 of 48   [Sort by: Featured          v] |  |
|  |                  |  |                                                      |  |
|  | Category         |  | +-------------+  +-------------+  +-------------+    |  |
|  | [x] Electronics  |  | | [Img 1:1]   |  | [Img 1:1]   |  | [Img 1:1]   |    |  |
|  | [ ] Books        |  | |             |  |             |  |             |    |  |
|  |                  |  | | Wireless    |  | Mechanical  |  | USB-C Hub   |    |  |
|  | Price Range      |  | | Headphones  |  | Keyboard    |  | 7-in-1      |    |  |
|  | (o) All          |  | | â˜…â˜…â˜…â˜…â˜† (214) |  | â˜…â˜…â˜…â˜…â˜… (89)  |  | â˜…â˜…â˜…â˜…â˜† (45)  |    |  |
|  | ( ) Under â‚¹1,000 |  | | â‚¹2,499      |  | â‚¹4,999      |  | â‚¹1,299      |    |  |
|  | ( ) â‚¹1,000-5,000 |  | | In Stock    |  | Low Stock   |  | In Stock    |    |  |
|  |                  |  | | [Add Cart]  |  | [Add Cart]  |  | [Add Cart]  |    |  |
|  | Customer Rating  |  | +-------------+  +-------------+  +-------------+    |  |
|  | â˜…â˜…â˜…â˜…â˜† & Up       |  +------------------------------------------------------+  |
|  +------------------+                                                            |
+----------------------------------------------------------------------------------+
```

### 7.2 Product Detail Page (`/products/:id`)
```text
+----------------------------------------------------------------------------------+
| Electronics > Audio > Headphones > Sony WH-1000XM5                               |
+----------------------------------------------------------------------------------+
| +--------+ +--------------------+ +--------------------------+ +---------------+ |
| | [img1] | |                    | | Sony WH-1000XM5 Wireless | | â‚¹24,990       | |
| | [img2] | |   MAIN PRODUCT     | | Noise Cancelling         | | FREE Delivery | |
| | [img3] | |   IMAGE (1:1)      | | â˜…â˜…â˜…â˜…â˜† 4.6 (342 ratings)  | |               | |
| | [img4] | |                    | | ------------------------ | | In Stock      | |
| +--------+ +--------------------+ | â‚¹24,990  M.R.P: â‚¹34,990  | | Qty: [ 1 v ]  | |
|                                   | Inclusive of all taxes   | |               | |
|                                   |                          | | [Add to Cart] | |
|                                   | Key Specifications:      | |  (#FFD814)    | |
|                                   | â€¢ 30-hour battery life   | | [  Buy Now  ] | |
|                                   | â€¢ Multipoint Bluetooth   | |  (#FFA41C)    | |
|                                   | â€¢ USB-C fast charging    | |               | |
|                                   +--------------------------+ | [â™¡ Wishlist]  | |
|                                                                +---------------+ |
+----------------------------------------------------------------------------------+
| Technical Specifications Table          | Customer Reviews & Write Review Form   |
+----------------------------------------------------------------------------------+
```

### 7.3 Cart & Wishlist (`/cart`, `/wishlist`)
```text
+----------------------------------------------------------------------------------+
| Shopping Cart                                         | Subtotal (2 items):      |
| Deselect all items                          Price     | â‚¹27,489.00               |
| ----------------------------------------------------- | [x] Eligible for FREE    |
| [âœ“] [Img] Sony WH-1000XM5 Wireless Headphones         |     Delivery             |
|           In Stock (#067D62)                          |                          |
|           Qty: [- 1 +] | Delete | Save for later      | [Proceed to Checkout]    |
|           â‚¹24,990.00                                  |  (#FFD814 pill)          |
| ----------------------------------------------------- +--------------------------+
| [âœ“] [Img] USB-C Hub 7-in-1 Adapter                                               |
|           In Stock | Qty: [- 1 +] | Delete | Save for later        â‚¹2,499.00     |
+----------------------------------------------------------------------------------+
| Saved for Later / Wishlist (2 items)                                             |
| +-------------------+  +-------------------+                                     |
| | [Img] Mechanical  |  | [Img] Laptop      |                                     |
| | Keyboard  â‚¹4,999  |  | Stand     â‚¹1,499  |                                     |
| | [Move to Cart]    |  | [Move to Cart]    |                                     |
| | Remove            |  | Remove            |                                     |
| +-------------------+  +-------------------+                                     |
+----------------------------------------------------------------------------------+
```

### 7.4 Checkout & Realistic Simulated Payment Gateway (`/checkout`)
```text
+----------------------------------------------------------------------------------+
| [#131921] [amazon.mvp]         Checkout (2 items)                        [ðŸ”’ SSL] |
+----------------------------------------------------------------------------------+
| 1. Delivery Address                                   | Order Summary            |
| +---------------------------------------------------+ | Items:       â‚¹27,489.00  |
| | (o) Rajesh Kumar, 42 MG Road, Bengaluru 560001    | | Delivery:        â‚¹0.00  |
| | ( ) Office: Tech Park, Whitefield, 560066         | | GST (18% incl): â‚¹4,193.24|
| | [+ Add a new delivery address]                    | | ------------------------ |
| +---------------------------------------------------+ | Order Total: â‚¹27,489.00  |
|                                                       |                          |
| 2. Payment Method                                     | [Place Your Order & Pay] |
| +---------------------------------------------------+ |  (#FFD814)               |
| | [Card]  | [UPI]  | [NetBanking]  | [Cash (COD)]   | +--------------------------+
| |---------------------------------------------------|                            |
| | Card Number: [4532 â€¢â€¢â€¢â€¢ â€¢â€¢â€¢â€¢ 8891        ]        |                            |
| | Expiry: [08/28]   CVV: [â€¢â€¢â€¢]   Name: [Rajesh K.]  |                            |
| +---------------------------------------------------+                            |
+----------------------------------------------------------------------------------+

--- REALISTIC SIMULATED PAYMENT GATEWAY MODAL (Triggered on Place Order for Card/UPI/NetBanking) ---
+------------------------------------------------------+
| [ðŸ”’ Secure Simulated Payment Gateway]        [X]     |
| Merchant: Amazon MVP Retail Pvt Ltd | â‚¹27,489.00     |
|------------------------------------------------------|
| Bank / UPI Verification (3D Secure / 2FA OTP)        |
| Enter 6-digit OTP sent to +91-98â€¢â€¢â€¢â€¢â€¢210:            |
|   [ 4 ] [ 8 ] [ 2 ] [ 9 ] [ 1 ] [ 0 ]   (01:45 left) |
|                                                      |
| [Verify & Complete Payment (#FF9900)]                |
|                                                      |
| --- QA / Demo Simulation Controls ---                |
| [Simulate Instant Success]  [Simulate Payment Fail]  |
+------------------------------------------------------+
```
**Payment UX State Machine:**
1. `IDLE` â†’ User selects Address + Payment Method (`CARD`, `UPI`, `NETBANKING`, `COD`).
2. `PROCESSING` â†’ For `COD`, order is placed immediately. For online methods, `OtpModalComponent` opens with a 1.2s simulated bank handshake spinner, then prompts for 6-digit OTP (`123456` or any valid demo code) or quick-test simulation buttons.
3. `SUCCESS` â†’ Navigates to `/orders/:id` with confirmation banner and GST Invoice download ready.
4. `FAILED` â†’ Displays `#CC0C39` error alert (`"Transaction declined by issuer bank"`) with **"Retry Payment"** or **"Switch Payment Method"** without losing cart items.

### 7.5 Orders & Downloadable GST PDF Invoice (`/orders`, `/orders/:id`)
```text
+----------------------------------------------------------------------------------+
| Your Orders                                     [Search all orders...] [Search]  |
| [All Orders]  [In Transit]  [Delivered]  [Cancelled]                             |
+----------------------------------------------------------------------------------+
| ORDER PLACED: 09 Dec 2026 | TOTAL: â‚¹27,489.00 | SHIP TO: Rajesh | #ORD-2026-0042 |
|                                                  [Download GST Invoice (PDF)]    |
|----------------------------------------------------------------------------------|
| Status Timeline:                                                                 |
|  (âœ“) Placed -------- (âœ“) Confirmed -------- (â—) Shipped -------- ( ) Delivered   |
|      09 Dec 10:15        09 Dec 10:16           09 Dec 16:40                     |
|----------------------------------------------------------------------------------|
| [Img] Sony WH-1000XM5 Wireless Headphones (Qty: 1)          [View Product]       |
|       â‚¹24,990.00                                            [Write a Review]     |
+----------------------------------------------------------------------------------+
```
**GST PDF Invoice Content Requirements:**
- Tax Invoice header, Seller Name & GSTIN, Buyer Billing/Shipping Address, Order ID & Date, Itemized Table (Description, HSN Code, Qty, Taxable Value, CGST 9%, SGST 9%, Total), Grand Total in numbers and words.

### 7.6 Admin Dashboard (`/admin`)
```text
+----------------------------------------------------------------------------------+
| [#131921] [amazon.mvp ADMIN]                                     [Back to Store] |
+----------------------------------------------------------------------------------+
| +----------------+ +----------------+ +----------------+ +----------------+      |
| | Total Revenue  | | Total Orders   | | Active SKUs    | | Low Stock (<5) |      |
| | â‚¹4,82,910      | | 142            | | 48             | | 3 Alerts       |      |
| +----------------+ +----------------+ +----------------+ +----------------+      |
|                                                                                  |
| [ Products Management ]   [ Orders & Fulfillment ]                               |
|----------------------------------------------------------------------------------|
| [+ Add New Product (#FF9900)]                Search SKU / Name: [_____________]  |
|                                                                                  |
| ID   | Product Name              | Category    | Price     | Stock | Actions     |
| -----|---------------------------|-------------|-----------|-------|------------ |
| #101 | Sony WH-1000XM5           | Electronics | â‚¹24,990   |  18   | [Edit][Del] |
| #102 | Mechanical Keyboard RGB   | Electronics | â‚¹4,999    |   3 âš  | [Edit][Del] |
+----------------------------------------------------------------------------------+
```
- **Orders & Fulfillment Tab:** Displays Order ID, Customer, Total, Payment Method/Status, and an inline `<select>` dropdown (`PLACED`, `CONFIRMED`, `SHIPPED`, `DELIVERED`, `CANCELLED`) that dispatches a `PATCH` update with optimistic UI feedback and toast confirmation.
