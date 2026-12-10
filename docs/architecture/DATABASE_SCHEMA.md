# Database Schema & Data Dictionary — Amazon MVP

> **Version:** 1.0.0 | **Status:** Approved | **Last Updated:** 2026-12-09
> **Ground Truth:** `backend/src/main/resources/db/migration/V1__init_schema.sql` through `V11__widen_derived_commerce_amounts.sql`

---

## 1. Entity-Relationship (ER) Diagram

```mermaid
erDiagram
    users ||--o{ refresh_tokens : "owns"
    users ||--o{ two_factor_challenges : "receives"
    users ||--o{ reviews : "writes"
    users ||--o{ cart_items : "has"
    users ||--o{ wishlist_items : "saves"
    users ||--o{ addresses : "maintains"
    users ||--o{ orders : "places"
    users ||--o{ payment_transactions : "initiates"

    categories ||--o{ products : "categorizes"
    products ||--o{ reviews : "receives"
    products ||--o{ cart_items : "in_cart"
    products ||--o{ wishlist_items : "in_wishlist"
    products ||--o{ order_items : "ordered_as"

    orders ||--o{ order_items : "contains"
    orders ||--o{ order_timeline : "tracks"
    orders ||--o{ payment_transactions : "settled_by"
    orders ||--|| invoices : "billed_by"

    users {
        BIGINT id PK
        VARCHAR_100 full_name
        VARCHAR_150 email UK
        VARCHAR_255 password_hash
        VARCHAR_20 phone
        VARCHAR_20 role
        BOOLEAN two_factor_enabled
        BOOLEAN enabled
        TIMESTAMP dpdp_consent_at
        VARCHAR_20 privacy_policy_version
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    refresh_tokens {
        BIGINT id PK
        VARCHAR_64 token_hash UK
        BIGINT user_id FK
        TIMESTAMP expires_at
        BOOLEAN revoked
    }

    two_factor_challenges {
        VARCHAR_64 id PK
        BIGINT user_id FK
        VARCHAR_100 otp_hash
        TIMESTAMP expires_at
        BOOLEAN consumed
        INTEGER attempt_count
        BOOLEAN locked
        INTEGER resend_count
    }

    categories {
        BIGINT id PK
        VARCHAR_100 name UK
        VARCHAR_100 slug UK
        VARCHAR_500 description
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    products {
        BIGINT id PK
        VARCHAR_64 sku UK
        VARCHAR_255 title
        VARCHAR_100 brand
        TEXT description
        NUMERIC_12_2 price
        NUMERIC_12_2 mrp
        INTEGER stock_quantity
        DOUBLE average_rating
        INTEGER review_count
        TEXT image_url
        TEXT gallery_urls
        BIGINT category_id FK
        NUMERIC_5_2 gst_rate_percent
        VARCHAR_16 hsn_code
        BIGINT version
        BOOLEAN is_prime_eligible
        BOOLEAN active
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    reviews {
        BIGINT id PK
        BIGINT product_id FK
        BIGINT user_id FK
        INTEGER rating
        VARCHAR_150 title
        TEXT comment
        BOOLEAN verified_purchase
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    payment_transactions {
        BIGINT id PK
        VARCHAR_64 transaction_id UK
        BIGINT order_id FK
        BIGINT user_id FK
        VARCHAR_24 status
        INTEGER attempt_count
        BIGINT version
    }

    cart_items {
        BIGINT id PK
        BIGINT user_id FK
        BIGINT product_id FK
        INTEGER quantity
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    wishlist_items {
        BIGINT id PK
        BIGINT user_id FK
        BIGINT product_id FK
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    addresses {
        BIGINT id PK
        BIGINT user_id FK
        VARCHAR_100 full_name
        VARCHAR_20 phone
        VARCHAR_255 line1
        VARCHAR_255 line2
        VARCHAR_100 city
        VARCHAR_100 state
        VARCHAR_20 postal_code (V15 Indian PIN check)
        VARCHAR_100 country
        BOOLEAN is_default
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    orders {
        BIGINT id PK
        VARCHAR_40 order_number UK
        BIGINT user_id FK
        VARCHAR_32 status
        NUMERIC_12_2 subtotal
        NUMERIC_12_2 cgst_amount
        NUMERIC_12_2 sgst_amount
        NUMERIC_12_2 shipping_fee
        NUMERIC_12_2 grand_total
        VARCHAR_100 shipping_full_name
        VARCHAR_20 shipping_phone
        VARCHAR_255 shipping_line1
        VARCHAR_255 shipping_line2
        VARCHAR_100 shipping_city
        VARCHAR_100 shipping_state
        VARCHAR_20 shipping_postal_code
        VARCHAR_100 shipping_country
        VARCHAR_500 delivery_notes
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    order_items {
        BIGINT id PK
        BIGINT order_id FK
        BIGINT product_id FK
        VARCHAR_255 product_title
        VARCHAR_64 sku
        TEXT image_url
        INTEGER quantity
        NUMERIC_12_2 unit_price
        NUMERIC_12_2 gst_amount
        NUMERIC_12_2 line_total
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    order_timeline {
        BIGINT id PK
        BIGINT order_id FK
        VARCHAR_32 status
        VARCHAR_500 note
        TIMESTAMP changed_at
    }

    payment_transactions {
        BIGINT id PK
        VARCHAR_64 transaction_id UK
        BIGINT order_id FK
        BIGINT user_id FK
        VARCHAR_20 payment_method
        VARCHAR_20 status
        NUMERIC_12_2 amount
        VARCHAR_10 currency
        VARCHAR_100 idempotency_key UK
        VARCHAR_100 masked_instrument
        VARCHAR_100 otp_hash
        TIMESTAMP otp_expires_at
        INTEGER attempt_count
        BIGINT version
        VARCHAR_255 failure_reason
        TIMESTAMP processed_at
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    invoices {
        BIGINT id PK
        VARCHAR_64 invoice_number UK
        BIGINT order_id FK_UK
        VARCHAR_32 gstin
        NUMERIC_12_2 subtotal
        NUMERIC_12_2 cgst_amount
        NUMERIC_12_2 sgst_amount
        NUMERIC_12_2 grand_total
        TIMESTAMP issued_at
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }
```

---

## 2. Complete Data Dictionary (`V1__init_schema.sql`)

All 14 tables use `BIGINT GENERATED BY DEFAULT AS IDENTITY` primary keys (except `two_factor_challenges.id` which is `VARCHAR(64)`) for 100% compatibility across **H2 (`MODE=PostgreSQL`)** and **PostgreSQL 16+**.

### 2.1 `users`
| Column | Type | Constraints | Description |
| :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK, IDENTITY` | Surrogate user identifier |
| `full_name` | `VARCHAR(100)` | `NOT NULL` | Display / legal name |
| `email` | `VARCHAR(150)` | `NOT NULL, UNIQUE` | Normalized login email |
| `password_hash` | `VARCHAR(255)` | `NOT NULL` | BCrypt password digest |
| `phone` | `VARCHAR(20)` | `NULL` | Contact phone number |
| `role` | `VARCHAR(20)` | `NOT NULL` | `CUSTOMER` or `ADMIN` |
| `two_factor_enabled` | `BOOLEAN` | `NOT NULL, DEFAULT TRUE` | Enforces 2FA OTP challenge on login |
| `enabled` | `BOOLEAN` | `NOT NULL, DEFAULT TRUE` | Account active flag |
| `created_at` | `TIMESTAMP` | `NOT NULL` | Record creation timestamp |
| `updated_at` | `TIMESTAMP` | `NOT NULL` | Last modification timestamp |
| `dpdp_consent_at` | `TIMESTAMP` | `NULL` | Time explicit privacy consent was recorded |
| `privacy_policy_version` | `VARCHAR(20)` | `DEFAULT '1.0'` | Policy version accepted at signup |

### 2.2 `refresh_tokens`
| Column | Type | Constraints | Description |
| :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK, IDENTITY` | Surrogate token ID |
| `token_hash` | `VARCHAR(64)` | `NOT NULL, UNIQUE` | SHA-256 digest of high-entropy opaque refresh token |
| `user_id` | `BIGINT` | `NOT NULL, FK -> users(id) ON DELETE CASCADE` | Owning user |
| `expires_at` | `TIMESTAMP` | `NOT NULL` | Expiration timestamp (7 days) |
| `revoked` | `BOOLEAN` | `NOT NULL, DEFAULT FALSE` | Revocation flag set on logout/rotation |

### 2.3 `two_factor_challenges`
| Column | Type | Constraints | Description |
| :--- | :--- | :--- | :--- |
| `id` | `VARCHAR(64)` | `PK` | UUID challenge identifier |
| `user_id` | `BIGINT` | `NOT NULL, FK -> users(id) ON DELETE CASCADE` | Target user |
| `otp_hash` | `VARCHAR(100)` | `NOT NULL` | BCrypt hash of 6-digit numeric OTP; raw OTP is never persisted |
| `expires_at` | `TIMESTAMP` | `NOT NULL` | 5-minute TTL expiration |
| `consumed` | `BOOLEAN` | `NOT NULL, DEFAULT FALSE` | Single-use consumption flag |
| `attempt_count` | `INTEGER` | `NOT NULL, DEFAULT 0` | Failed OTP verification attempts |
| `locked` | `BOOLEAN` | `NOT NULL, DEFAULT FALSE` | Challenge lockout state |
| `resend_count` | `INTEGER` | `NOT NULL, DEFAULT 0` | OTP resend count |

### 2.3a `otp_delivery_outbox` (V23, V26)
| Column | Type | Constraints | Description |
| :--- | :--- | :--- | :--- |
| `id` | `VARCHAR(36)` | `PK` | Outbox UUID; also bound as AES-GCM associated data |
| `recipient` | `VARCHAR(254)` | `NOT NULL` | Destination email |
| `purpose` | `VARCHAR(32)` | `NOT NULL` | User-facing OTP context |
| `encrypted_code` | `VARCHAR(128)` | `NOT NULL` | Base64 nonce + AES-GCM ciphertext; no plaintext OTP |
| `encryption_key_id` | `VARCHAR(64)` | `NOT NULL` | V26 keyring identifier; existing V23 rows are backfilled to `legacy` |
| `reference_type`, `reference_id` | `VARCHAR(32)`, `VARCHAR(64)` | `NOT NULL` | Current 2FA challenge or payment transaction |
| `expected_code_hash` | `VARCHAR(100)` | `NOT NULL` | BCrypt value used to suppress stale resend jobs |
| `expires_at` | `TIMESTAMP` | `NOT NULL` | OTP delivery deadline |
| `status` | `VARCHAR(16)` | `NOT NULL` | `PENDING`, `PROCESSING`, `DELIVERED`, `EXPIRED`, or `FAILED` |
| `attempt_count` | `INTEGER` | `NOT NULL, CHECK 0..5` | Bounded delivery retry count |
| `next_attempt_at`, `lease_until` | `TIMESTAMP`, `TIMESTAMP NULL` | `NOT NULL`, nullable | Retry eligibility and expiring worker claim |
| `last_failure_type`, `delivered_at` | `VARCHAR(100) NULL`, `TIMESTAMP NULL` | nullable | Failure class only (no mail content); terminal success time |
| `version`, `created_at`, `updated_at` | `BIGINT`, `TIMESTAMP`, `TIMESTAMP` | `NOT NULL` | Optimistic version and audit timestamps |

Outbox payload encryption uses AES-256-GCM with a random 96-bit nonce and AAD binding row ID, recipient, purpose and challenge reference. V26 adds a per-row key ID and maintains legacy V23 decrypt compatibility. Configure key IDs and rotation via `OTP_OUTBOX_KEYRING` and `OTP_OUTBOX_ACTIVE_KEY_ID`; retain old keys until their pending/processing rows drain. The production dispatcher claims bounded batches, sends outside database transactions, retries transient failures at most five times, and removes terminal rows after seven days. Delivery is at-least-once.

### 2.4 `categories`
| Column | Type | Constraints | Description |
| :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK, IDENTITY` | Category identifier |
| `name` | `VARCHAR(100)` | `NOT NULL, UNIQUE` | Category display name |
| `slug` | `VARCHAR(100)` | `NOT NULL, UNIQUE` | URL-safe slug |
| `description` | `VARCHAR(500)` | `NULL` | Category summary |
| `created_at` / `updated_at` | `TIMESTAMP` | `NOT NULL` | Audit timestamps |

### 2.5 `products`
| Column | Type | Constraints | Description |
| :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK, IDENTITY` | Product identifier |
| `sku` | `VARCHAR(64)` | `NOT NULL, UNIQUE` | Stock Keeping Unit |
| `title` | `VARCHAR(255)` | `NOT NULL` | Product title |
| `brand` | `VARCHAR(100)` | `NULL` | Brand / publisher name |
| `description` | `TEXT` | `NOT NULL` | Full product description |
| `price` | `NUMERIC(12,2)` | `NOT NULL` | Selling price in INR |
| `mrp` | `NUMERIC(12,2)` | `NOT NULL` | Maximum Retail Price in INR |
| `stock_quantity` | `INTEGER` | `NOT NULL` | Physical on-hand inventory |
| `reserved_quantity` | `INTEGER` | `NOT NULL, DEFAULT 0` | Units held for unpaid checkout; constrained between zero and physical stock (V16) |
| `average_rating` | `DOUBLE PRECISION` | `NOT NULL, DEFAULT 0.0` | Computed average star rating |
| `review_count` | `INTEGER` | `NOT NULL, DEFAULT 0` | Total review count |
| `image_url` | `TEXT` | `NULL` | Primary image URL or inline SVG data URI |
| `gallery_urls` | `TEXT` | `NULL` | Additional gallery image URLs |
| `category_id` | `BIGINT` | `NOT NULL, FK -> categories(id)` | Parent category |
| `is_prime_eligible` | `BOOLEAN` | `NOT NULL, DEFAULT TRUE` | Prime badge eligibility |
| `active` | `BOOLEAN` | `NOT NULL, DEFAULT TRUE` | Soft-delete / catalog visibility flag |
| `gst_rate_percent` | `NUMERIC(5,2)` | `NOT NULL, DEFAULT 18.00` | Product GST rate in percent |
| `hsn_code` | `VARCHAR(16)` | `NULL` | GST HSN classification code; V14 restricts values to 4, 6, or 8 ASCII digits |
| `version` | `BIGINT` | `NOT NULL, DEFAULT 0` | Optimistic locking version |
| `created_at` / `updated_at` | `TIMESTAMP` | `NOT NULL` | Audit timestamps |

### 2.6 `reviews`, `cart_items`, `wishlist_items`, `addresses`
- **`reviews`**: `id (PK)`, `product_id (FK -> products CASCADE)`, `user_id (FK -> users CASCADE)`, `rating (INTEGER)`, `title (VARCHAR 150)`, `comment (TEXT)`, `verified_purchase (BOOLEAN DEFAULT FALSE)`, `created_at`, `updated_at`. Unique constraint `uq_reviews_product_user (product_id, user_id)`.
- **`cart_items`**: `id (PK)`, `user_id (FK -> users CASCADE)`, `product_id (FK -> products CASCADE)`, `quantity (INTEGER)`, `created_at`, `updated_at`. Unique constraint `uq_cart_items_user_product (user_id, product_id)`.
- **`wishlist_items`**: `id (PK)`, `user_id (FK -> users CASCADE)`, `product_id (FK -> products CASCADE)`, `created_at`, `updated_at`. Unique constraint `uq_wishlist_items_user_product (user_id, product_id)`.
- **`addresses`**: `id (PK)`, `user_id (FK -> users CASCADE)`, `default_user_id (nullable owner key)`, `full_name (100)`, `phone (20)`, `line1 (255)`, `line2 (255)`, `landmark (255, nullable)`, `city (100)`, `state (100)`, `postal_code (20)`, `country (100 DEFAULT 'India')`, `is_default (BOOLEAN DEFAULT FALSE)`, `created_at`, `updated_at`. V13 checks that `default_user_id` agrees with the owner/default flag and uniquely indexes it, allowing at most one default per user on both PostgreSQL and H2.

### 2.7 `orders`, `order_items`, `order_timeline`
- **`orders`**: `id (PK)`, `order_number (VARCHAR 40 UNIQUE)`, `user_id (FK -> users)`, `status (VARCHAR 32)`, `subtotal`, `cgst_amount`, `sgst_amount`, `igst_amount`, `shipping_fee`, `grand_total` (all `NUMERIC(16,2)`, widened in V11), `version (BIGINT, default 0)`, `inventory_reservation_expires_at` (nullable deadline for an active checkout hold, V16), immutable shipping snapshot (`shipping_full_name`, `shipping_phone`, `shipping_line1`, `shipping_line2`, `shipping_city`, `shipping_state`, `shipping_postal_code`, `shipping_country`), `delivery_notes (500)`, `created_at`, `updated_at`.
- **`order_items`**: `id (PK)`, `order_id (FK -> orders CASCADE)`, `product_id (FK -> products)`, `product_title (255)`, `sku (64)`, `image_url (TEXT)`, `quantity (INTEGER)`, `unit_price`, tax amounts/rates and `line_total` (`NUMERIC(16,2)` where monetary), `created_at`, `updated_at`.
- **`order_timeline`**: `id (PK)`, `order_id (FK -> orders CASCADE)`, `status (VARCHAR 32)`, `note (VARCHAR 500)`, `changed_at (TIMESTAMP)`.

### 2.8 `payments` & `invoices`
- **`payments`**: unused legacy table declared in V1. The application does not read or write it. V7 removes its obsolete plaintext OTP column while retaining the table for compatibility.
- **`payment_transactions`**: current payment state (created in V4; hardened in V6), with `id (PK)`, `transaction_id (VARCHAR 64 UNIQUE)`, `order_id (FK -> orders)`, `user_id (FK -> users)`, `payment_method (VARCHAR 20)`, `status (VARCHAR 20: INITIATED, OTP_REQUIRED, SUCCEEDED, FAILED, REFUND_INITIATED, REFUNDED, RECONCILIATION, COLLECTION_PENDING, COLLECTED, CANCELLED)`, `amount (NUMERIC(16,2))`, `currency (VARCHAR 10 DEFAULT 'INR')`, `idempotency_key (VARCHAR 100 UNIQUE)`, `masked_instrument (100)`, `otp_hash (VARCHAR 100, nullable)`, `otp_expires_at`, `failure_reason (255)`, provider order/payment references (unique nullable columns added in V21), provider refund reference (unique nullable column added in V22), `refund_attempt_count`, `refund_next_attempt_at`, and `refund_lease_until` (durable provider refund dispatch/retry state added in V27), `attempt_count`, `version`, `processed_at`, `created_at`, `updated_at`. Razorpay refunds persist intent during cancellation, dispatch outside the order transaction, and retry transient failures up to eight times using the stable `refund-{transaction_id}` idempotency key. Signed provider events move accepted refunds to `REFUNDED`; exhausted or mismatched attempts enter `RECONCILIATION`.
- **`cod_collection_events` (V24)**: one immutable reconciliation event per payment (`payment_transaction_id` unique FK), required collector/admin FK, collection timestamp, optional 100-character receipt reference, and audit timestamps. `COLLECTED` is a terminal payment status, and dashboard captured revenue includes these reconciled COD payments.
- **`cart_merge_receipts` (V25)**: one durable receipt per `(user_id, merge_id)` with a cascading user FK and audit timestamps. The cart-merge endpoint uses the user-scoped key to return the current cart for a replay without applying guest quantities again.
- **`razorpay_webhook_events` (V21)**: durable provider event inbox keyed by unique `event_id`, with event type, processing timestamp, and creation timestamp. The webhook endpoint verifies the HMAC over the exact raw request body before storing/deduplicating events.
- **`invoices`**: `id (PK)`, `invoice_number (VARCHAR 64 UNIQUE)`, `order_id (FK -> orders, UNIQUE)`, `gstin (VARCHAR 32)`, `subtotal`, `cgst_amount`, `sgst_amount`, `igst_amount`, `grand_total` (`NUMERIC(16,2)`), `issued_at`, `created_at`, `updated_at`.

### 2.9 `inventory_reservations` (V16)
- `id (PK)`, `order_id (FK -> orders)`, `order_item_id (FK -> order_items, UNIQUE)`, `product_id (FK -> products)`, `quantity (INTEGER > 0)`, `status (VARCHAR: ACTIVE, CONSUMED, RELEASED, RESTOCKED)`, `expires_at`, nullable `resolved_at`, optimistic `version`, and audit timestamps.
- `idx_inventory_reservations_status_expiry` supports bounded cleanup of expired active holds. Active rows reserve units reflected by `products.reserved_quantity`; terminal rows provide an audit trail and prevent replayed release/restock operations.

V10 adds database checks for positive product price, MRP not below price, nonnegative stock/order totals, valid product rating/GST/review count, cart and order-line quantity bounds, review rating 1–5, positive payment amount, and bounded 2FA/payment attempt and resend counts. These checks protect writes that bypass HTTP Bean Validation. V11 widens derived order, payment, and invoice amount columns to NUMERIC(16,2) so valid catalog prices multiplied by the maximum supported cart quantity and tax rate do not overflow NUMERIC(12,2).

Schema additions and lockout/version columns are introduced by V5; V6 removes stored bearer tokens and OTP plaintext in active authentication/payment tables. Applying V6 revokes existing refresh sessions and consumes existing 2FA challenges. V7 removes the OTP column from the unused legacy payments table. V8 invalidates legacy OTP-required transactions and cancels their pending orders; V9 corrects inventory for pending orders because stock is deducted only after successful payment. V10 enforces persisted commerce ranges and OTP attempt/resend bounds. V11 widens derived monetary columns. Prior migrations remain immutable.

V13 repairs historical duplicate default addresses and enforces at most one default address per owner with a nullable unique key and consistency check supported by both PostgreSQL and H2. V14 validates optional product HSN syntax. V15 enforces the six-digit Indian PIN rule in `addresses.postal_code`; existing invalid rows must be corrected before migration. Inventory bulk mutations increment `products.version` and `updated_at`, preserving optimistic-lock detection for concurrent admin edits.

V16 introduces atomic checkout reservations. `inventory_reservations` records one hold per order line with `ACTIVE`, `CONSUMED`, `RELEASED`, or `RESTOCKED` lifecycle state and timestamps. Checkout increments `reserved_quantity` only when sufficient unreserved stock remains; successful COD/payment reduces both reserved and physical quantities, while failures/cancellations release holds. A database constraint prevents reserved stock exceeding physical stock. Product APIs expose physical `stockQuantity`, `reservedQuantity`, and derived `availableStockQuantity`; catalog/cart availability uses the derived quantity. Production runs an expiry cleanup task for abandoned holds.

V17 disables the fixed demo buyer and administrator accounts and deactivates V2 catalog examples with unverified HSN data in migrated production databases. The local `dev` profile explicitly enables those fixtures for development only. Production bootstraps a unique initial administrator from environment-provided credentials only when no enabled administrator exists; its password is BCrypt-hashed and 2FA is enabled.

V21 adds unique Razorpay provider order/payment references and a durable webhook event inbox. V22 adds a unique provider refund reference, V23 adds the encrypted OTP mail outbox, V24 adds COD collection audit events, V25 adds user-scoped guest-cart merge receipts, V26 adds per-row OTP outbox key IDs while backfilling legacy rows to `legacy`; V27 adds durable Razorpay refund retry state and a bounded dispatcher index. V25 replays return the current cart without applying the same guest quantities twice; the frontend retains its UUID and payload after a failed request so it can retry safely.

---

## 3. Indexes (`V1__init_schema.sql`)

| Index Name | Table & Columns | Purpose |
| :--- | :--- | :--- |
| `idx_products_category_active` | `products(category_id, active)` | Accelerates category + active catalog filtering |
| `idx_products_price` | `products(price)` | Optimizes price-range filters and price sorting |
| `idx_reviews_product` | `reviews(product_id)` | Fast paginated review lookup per product |
| `idx_cart_items_user` | `cart_items(user_id)` | User cart retrieval |
| `idx_wishlist_items_user` | `wishlist_items(user_id)` | User wishlist retrieval |
| `idx_addresses_user` | `addresses(user_id)` | User address book retrieval |
| `idx_orders_user` | `orders(user_id)` | Customer order history pagination |
| `idx_payments_order` | `payments(order_id)` | Payment lookup by order |

---

## 4. Seeded Dataset Summary (`V2__seed_data.sql`)

| Entity | Seeded Records | Highlights |
| :--- | :--- | :--- |
| **Users** | 2 | `buyer@amazonmvp.com` (`CUSTOMER`, `two_factor_enabled=TRUE`) and `admin@amazonmvp.com` (`ADMIN`, `two_factor_enabled=TRUE`), both BCrypt-hashed. |
| **Addresses** | 1 | Default Bengaluru, Karnataka (`560038`) address for `buyer@amazonmvp.com`. |
| **Categories** | 5 | `electronics`, `fashion`, `home-kitchen`, `books`, `appliances`. |
| **Products** | 24 | 5 Electronics (`ELC-1001`..`1005`), 5 Fashion (`FSH-2001`..`2005`), 5 Home & Kitchen (`HMK-3001`..`3005`), 5 Books (`BOK-4001`..`4005`), 4 Appliances (`APL-5001`..`5004`) with inline SVG product artwork. |
