/**
 * Store checkout and delivery values mirrored for display from backend policy.
 * FREE_SHIPPING_THRESHOLD should match CartServiceHelper.FREE_SHIPPING_THRESHOLD.
 * Follow-up: expose these values through a backend config endpoint.
 */
export const FREE_SHIPPING_THRESHOLD = 499;
export const STANDARD_DELIVERY_FEE = 49;
export const COD_MAX_ORDER_TOTAL = 50_000;
export const MAX_CART_LINE_QUANTITY = 20;
export const LOW_STOCK_THRESHOLD = 5;
export const PRODUCT_PRICE_FILTER_MAX = 100_000;
export const PRODUCT_PRICE_FILTER_STEP = 500;
export const PRODUCT_PRICE_FILTER_PRESETS = [
  { label: 'Any price', min: undefined, max: undefined },
  { label: 'Under ₹1,000', min: undefined, max: 999.99 },
  { label: '₹1,000 to under ₹5,000', min: 1000, max: 4999.99 },
  { label: '₹5,000 and above', min: 5000, max: undefined }
] as const;

