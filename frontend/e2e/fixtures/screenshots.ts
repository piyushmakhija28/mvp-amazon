import type { Page } from '@playwright/test';
import type {
  AdminDashboardAnalyticsDto,
  AdminDashboardDto,
} from '../../src/app/dto/admin/admin-dashboard.dto';
import type {
  AdminReviewDto,
  InventoryAdjustmentDto,
} from '../../src/app/dto/admin/admin-operations.dto';
import type {
  ApiResponseDto,
  CartDto,
  CategoryDto,
  PageDto,
  PaymentConfigurationDto,
  ProductDto,
  ProductSummaryDto,
  CouponDto,
  ReturnRequestDto,
  SupportTicketDto,
  UserSummaryDto,
  ReviewDto,
  UserDto,
} from '../../src/app/dto/shared';

const buyer: UserDto = {
  id: 1,
  fullName: 'Marketlane customer',
  email: 'customer@example.test',
  role: 'CUSTOMER',
  twoFactorEnabled: true,
  enabled: true,
  createdAt: '2026-01-01T00:00:00Z',
};

const emptyCart: CartDto = {
  id: 1,
  items: [
    {
      id: 101,
      productId: 16,
      title: 'Tri-Ply Steel Kadai',
      imageUrl: illustration('#e8e2d7', '#315d53', 'kadai'),
      unitPrice: 1499,
      quantity: 1,
      lineTotal: 1499,
      availableStockQuantity: 18,
      inStock: true,
    },
    {
      id: 102,
      productId: 17,
      title: 'Cast Iron Cookware Set',
      imageUrl: illustration('#e7ded0', '#8c5d37', 'cookware'),
      unitPrice: 2399,
      quantity: 1,
      lineTotal: 2399,
      availableStockQuantity: 4,
      inStock: true,
    },
  ],
  totalItems: 2,
  subtotal: 3898,
  estimatedGst: 701.64,
  deliveryFee: 0,
  grandTotal: 4599.64,
};

const emptyPage: PageDto<never> = {
  content: [],
  pagination: {
    page: 0,
    size: 20,
    totalElements: 0,
    totalPages: 0,
    last: true,
  },
};

const sampleOrders: PageDto<
  import('../../src/app/dto/shared').OrderSummaryDto
> = {
  content: [
    {
      id: 701,
      orderNumber: 'ML-2026-0701',
      status: 'SHIPPED',
      itemCount: 2,
      grandTotal: 4599.64,
      createdAt: '2026-12-04T10:30:00Z',
      paymentMethod: 'UPI',
      paymentStatus: 'SUCCEEDED',
      primaryItemTitle: 'Tri-Ply Steel Kadai',
      primaryItemImageUrl: illustration('#e8e2d7', '#315d53', 'kadai'),
    },
  ],
  pagination: {
    page: 0,
    size: 20,
    totalElements: 1,
    totalPages: 1,
    last: true,
  },
};

const sampleOrderDetail = {
  id: 701,
  orderNumber: 'ML-2026-0701',
  status: 'SHIPPED',
  subtotal: 3898,
  cgstAmount: 350.82,
  sgstAmount: 350.82,
  igstAmount: 0,
  shippingFee: 0,
  grandTotal: 4599.64,
  shippingFullName: 'Marketlane customer',
  shippingPhone: '+919876543210',
  shippingLine1: '12 Lake View Road',
  shippingCity: 'Pune',
  shippingState: 'Maharashtra',
  shippingPostalCode: '411001',
  shippingCountry: 'India',
  shippingCarrier: 'Blue Dart',
  trackingNumber: 'BD4820195',
  shippedAt: '2026-12-06T10:30:00Z',
  items: [
    {
      id: 101,
      productId: 16,
      productTitle: 'Tri-Ply Steel Kadai',
      imageUrl: illustration('#e8e2d7', '#315d53', 'kadai'),
      sku: 'ML-KIT-016',
      quantity: 1,
      unitPrice: 1499,
      gstAmount: 269.82,
      lineTotal: 1499,
    },
    {
      id: 102,
      productId: 17,
      productTitle: 'Cast Iron Cookware Set',
      imageUrl: illustration('#e7ded0', '#8c5d37', 'cookware'),
      sku: 'ML-KIT-017',
      quantity: 1,
      unitPrice: 2399,
      gstAmount: 431.82,
      lineTotal: 2399,
    },
  ],
  timeline: [
    {
      status: 'PLACED',
      note: 'Order placed',
      changedAt: '2026-12-04T10:30:00Z',
    },
    {
      status: 'SHIPPED',
      note: 'Handed to Blue Dart',
      changedAt: '2026-12-06T10:30:00Z',
    },
  ],
  createdAt: '2026-12-04T10:30:00Z',
};

const sampleAddress = {
  id: 501,
  fullName: 'Marketlane customer',
  phone: '+919876543210',
  line1: '12 Lake View Road',
  city: 'Pune',
  state: 'Maharashtra',
  postalCode: '411001',
  country: 'India',
  isDefault: true,
};

const paymentConfig: PaymentConfigurationDto = { razorpayEnabled: false };

const categories: readonly CategoryDto[] = [
  { id: 1, name: 'Home & Kitchen', slug: 'home-kitchen', productCount: 8 },
  { id: 2, name: 'Electronics', slug: 'electronics', productCount: 4 },
  { id: 3, name: 'Books', slug: 'books', productCount: 3 },
  { id: 4, name: 'Fashion', slug: 'fashion', productCount: 2 },
];

function illustration(
  background: string,
  foreground: string,
  item: string,
): string {
  const artwork: Record<string, string> = {
    kadai:
      '<ellipse cx="200" cy="240" rx="128" ry="28" fill="#16181d" opacity=".1"/><path d="M95 177h210l-16 95a31 31 0 0 1-31 26h-116a31 31 0 0 1-31-26l-16-95Z" fill="url(#metal)"/><path d="M102 188H67v24h42m184-24h35v24h-42" fill="none" stroke="#717a78" stroke-width="12" stroke-linecap="round"/><ellipse cx="200" cy="178" rx="106" ry="24" fill="#d8d6ce"/><ellipse cx="200" cy="176" rx="91" ry="15" fill="#faf8f2"/><path d="M184 145c0-17 32-17 32 0" fill="none" stroke="#717a78" stroke-width="8" stroke-linecap="round"/>',
    cookware:
      '<ellipse cx="200" cy="266" rx="132" ry="25" fill="#16181d" opacity=".1"/><path d="M74 190h112l-12 73a24 24 0 0 1-24 20h-40a24 24 0 0 1-24-20l-12-73Zm126-32h126l-14 105a24 24 0 0 1-24 20h-50a24 24 0 0 1-24-20l-14-105Z" fill="url(#iron)"/><path d="M88 200H54v19h37m155-19h40v19h-39" fill="none" stroke="#393b38" stroke-width="10" stroke-linecap="round"/><ellipse cx="130" cy="190" rx="56" ry="13" fill="#5b5147"/><ellipse cx="263" cy="157" rx="63" ry="16" fill="#51483f"/><path d="M250 134c0-13 26-13 26 0" fill="none" stroke="#393b38" stroke-width="7" stroke-linecap="round"/>',
    linen:
      '<path d="M117 63h166l20 274H97l20-274Z" fill="#f0e7d7"/><path d="M127 67h14v266h-14zm34 0h7v266h-7zm35 0h14v266h-14zm38 0h7v266h-7zm27 0h8v266h-8z" fill="${foreground}" opacity=".56"/><path d="M105 111h190m-194 32h194m-198 32h198m-202 32h202m-206 32h206m-210 32h210m-214 32h214" stroke="#fff" stroke-width="5" opacity=".52"/>',
    speaker:
      '<ellipse cx="200" cy="290" rx="92" ry="18" fill="#16181d" opacity=".12"/><rect x="120" y="70" width="160" height="260" rx="38" fill="url(#speaker)"/><rect x="131" y="82" width="138" height="236" rx="31" fill="${foreground}"/><circle cx="200" cy="177" r="47" fill="#243534"/><circle cx="200" cy="177" r="34" fill="#425b58"/><circle cx="200" cy="177" r="8" fill="#d9ddd7"/><circle cx="200" cy="257" r="24" fill="#263a39"/><circle cx="200" cy="257" r="7" fill="#d9ddd7"/>',
    lamp: '<ellipse cx="200" cy="328" rx="83" ry="16" fill="#16181d" opacity=".12"/><path d="M190 138h20v156h-20z" fill="#68675d"/><path d="M143 132 173 70h54l30 62-18 12h-78l-18-12Z" fill="${foreground}"/><ellipse cx="200" cy="136" rx="58" ry="12" fill="#c7bba0"/><path d="M158 295h84l18 28H140l18-28Z" fill="#55564f"/><ellipse cx="200" cy="292" rx="42" ry="9" fill="#79796d"/>',
    book: '<path d="M117 58h164v282H117z" fill="${foreground}"/><path d="M131 72h135v252H131z" fill="#a96847"/><path d="M145 182h107M145 198h83" stroke="#f3e8d7" stroke-width="7" stroke-linecap="round" opacity=".9"/><circle cx="198" cy="140" r="28" fill="#e7c795"/><path d="M198 114v52m-22-26h44" stroke="#a96847" stroke-width="5"/><path d="M117 58h14v282h-14z" fill="#824d38"/>',
    shirt:
      '<path d="m145 86 36-22h38l36 22 47 37-34 48-30-19v160H162V152l-30 19-34-48 47-37Z" fill="${foreground}"/><path d="m181 64 19 34 19-34m-38 0 19 34-25 24-30-36m74 12 25 24 30-36" fill="none" stroke="#d8e0d9" stroke-width="7" stroke-linejoin="round"/><path d="M196 121v181" stroke="#d8e0d9" stroke-width="4" opacity=".8"/><circle cx="202" cy="158" r="3" fill="#d8e0d9"/><circle cx="202" cy="191" r="3" fill="#d8e0d9"/><circle cx="202" cy="224" r="3" fill="#d8e0d9"/>',
  };
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 400 400"><defs><linearGradient id="metal" x1="0" y1="0" x2="1" y2="1"><stop stop-color="#faf9f5"/><stop offset=".55" stop-color="#b8bfbd"/><stop offset="1" stop-color="#747d7b"/></linearGradient><linearGradient id="iron" x1="0" y1="0" x2="1" y2="1"><stop stop-color="#262925"/><stop offset=".5" stop-color="#62594f"/><stop offset="1" stop-color="#342f2a"/></linearGradient><linearGradient id="speaker" x1="0" y1="0" x2="1" y2="1"><stop stop-color="#536864"/><stop offset="1" stop-color="#243635"/></linearGradient></defs><rect width="400" height="400" rx="24" fill="${background}"/><circle cx="200" cy="200" r="158" fill="#fff" opacity=".28"/>${artwork[item] ?? artwork.kadai}</svg>`;
  return `data:image/svg+xml,${encodeURIComponent(svg)}`;
}

const products: readonly ProductSummaryDto[] = [
  {
    id: 16,
    sku: 'ML-KIT-016',
    title: 'Tri-Ply Steel Kadai',
    brand: 'Marketlane Home',
    price: 1499,
    mrp: 1999,
    discountPercent: 25,
    averageRating: 4.3,
    reviewCount: 120,
    stockQuantity: 18,
    availableStockQuantity: 18,
    imageUrl: illustration('#e8e2d7', '#315d53', 'kadai'),
    categoryName: 'Home & Kitchen',
    isPrimeEligible: false,
  },
  {
    id: 17,
    sku: 'ML-KIT-017',
    title: 'Cast Iron Cookware Set',
    brand: 'Marketlane Home',
    price: 2399,
    mrp: 2999,
    discountPercent: 20,
    averageRating: 4.6,
    reviewCount: 48,
    stockQuantity: 4,
    availableStockQuantity: 4,
    imageUrl: illustration('#e7ded0', '#8c5d37', 'cookware'),
    categoryName: 'Home & Kitchen',
    isPrimeEligible: false,
  },
  {
    id: 18,
    sku: 'ML-KIT-018',
    title: 'Linen Table Runner',
    brand: 'Field & Loom',
    price: 799,
    mrp: 999,
    discountPercent: 20,
    averageRating: 0,
    reviewCount: 0,
    stockQuantity: 0,
    availableStockQuantity: 0,
    imageUrl: illustration('#eeeae1', '#829181', 'linen'),
    categoryName: 'Home & Kitchen',
    isPrimeEligible: false,
  },
  {
    id: 19,
    sku: 'ML-ELC-019',
    title: 'Compact Bluetooth Speaker',
    brand: 'Northline Audio',
    price: 1899,
    mrp: 2499,
    discountPercent: 24,
    averageRating: 4.5,
    reviewCount: 86,
    stockQuantity: 36,
    availableStockQuantity: 36,
    imageUrl: illustration('#e3e7e4', '#334b4b', 'speaker'),
    categoryName: 'Electronics',
    isPrimeEligible: false,
  },
  {
    id: 20,
    sku: 'ML-ELC-020',
    title: 'Wireless Desk Lamp',
    brand: 'Northline',
    price: 1299,
    mrp: 1599,
    discountPercent: 19,
    averageRating: 4.1,
    reviewCount: 12,
    stockQuantity: 8,
    availableStockQuantity: 8,
    imageUrl: illustration('#e8e4dc', '#706b5c', 'lamp'),
    categoryName: 'Electronics',
    isPrimeEligible: false,
  },
  {
    id: 21,
    sku: 'ML-BOK-021',
    title: 'The Art of Everyday Cooking',
    brand: 'Common Table Press',
    price: 499,
    mrp: 599,
    discountPercent: 17,
    averageRating: 4.8,
    reviewCount: 31,
    stockQuantity: 22,
    availableStockQuantity: 22,
    imageUrl: illustration('#e8e0d8', '#9b5c3d', 'book'),
    categoryName: 'Books',
    isPrimeEligible: false,
  },
  {
    id: 22,
    sku: 'ML-FAS-022',
    title: 'Cotton Overshirt',
    brand: 'Field & Loom',
    price: 1599,
    mrp: 1999,
    discountPercent: 20,
    averageRating: 4.2,
    reviewCount: 23,
    stockQuantity: 3,
    availableStockQuantity: 3,
    imageUrl: illustration('#e1e7e2', '#596f60', 'shirt'),
    categoryName: 'Fashion',
    isPrimeEligible: false,
  },
];

const productDetail: ProductDto = {
  ...products[0],
  description: 'A balanced tri-ply cooking surface for everyday meals.',
  gstRatePercent: 18,
  ratingHistogram: { 5: 72, 4: 32, 3: 10, 2: 4, 1: 2 },
  galleryUrls: [
    products[0].imageUrl ?? '',
    illustration('#f0ede6', '#315d53', 'kadai'),
  ],
  category: categories[0],
  active: true,
  createdAt: '2026-01-01T00:00:00Z',
};

const dashboard: AdminDashboardDto = {
  totalRevenue: 12500,
  totalOrders: 8,
  pendingOrders: 2,
  totalProducts: products.length,
  lowStockProducts: 2,
  lowStockProductList: [products[1], products[2]],
  totalUsers: 5,
};

const analytics: AdminDashboardAnalyticsDto = {
  range: '30d',
  periodStart: '2026-11-11',
  periodEndExclusive: '2026-12-11',
  previousPeriodStart: '2026-10-12',
  previousPeriodEndExclusive: '2026-11-11',
  timezone: 'Asia/Kolkata',
  revenue: { current: 12500, previous: 10000, changePercent: 25 },
  orders: { current: 8, previous: 6, changePercent: 33.3 },
  activeCustomers: { current: 5, previous: 4, changePercent: 25 },
  conversionTrackingAvailable: false,
  conversionRatePercent: null,
  series: [
    {
      bucketStart: '2026-11-17',
      label: 'Nov 17',
      capturedRevenue: 4800,
      orders: 3,
    },
    {
      bucketStart: '2026-11-24',
      label: 'Nov 24',
      capturedRevenue: 7200,
      orders: 5,
    },
    {
      bucketStart: '2026-12-01',
      label: 'Dec 1',
      capturedRevenue: 12500,
      orders: 8,
    },
  ],
  orderStatuses: [
    { status: 'PAID', count: 5 },
    { status: 'SHIPPED', count: 2 },
    { status: 'PENDING', count: 1 },
  ],
  topProducts: products.slice(0, 3).map((product, index) => ({
    productId: product.id,
    sku: product.sku,
    title: product.title,
    categoryName: product.categoryName,
    imageUrl: product.imageUrl,
    unitsSold: 12 - index * 3,
    revenue: product.price * (12 - index * 3),
  })),
};

const adminProducts: readonly ProductDto[] = products.map((product) => ({
  ...product,
  description: `${product.title} for everyday use.`,
  gstRatePercent: 18,
  ratingHistogram: {},
  category: categories.find(
    (category) => category.name === product.categoryName,
  ),
  active: true,
  createdAt: '2026-01-01T00:00:00Z',
}));

const adminOrders: PageDto<import('../../src/app/dto/shared').OrderSummaryDto> =
  {
    content: [
      { ...sampleOrders.content[0], customerName: 'Mira Shah' },
      {
        id: 702,
        orderNumber: 'ML-2026-0702',
        customerName: 'Arun Nair',
        status: 'PENDING',
        itemCount: 1,
        grandTotal: 1899,
        createdAt: '2026-12-05T12:10:00Z',
        paymentMethod: 'COD',
        paymentStatus: 'PENDING',
        primaryItemTitle: 'Compact Bluetooth Speaker',
      },
      {
        id: 703,
        orderNumber: 'ML-2026-0703',
        customerName: 'Leena Rao',
        status: 'PAID',
        itemCount: 1,
        grandTotal: 1299,
        createdAt: '2026-12-06T09:20:00Z',
        paymentMethod: 'UPI',
        paymentStatus: 'SUCCEEDED',
        primaryItemTitle: 'Wireless Desk Lamp',
      },
    ],
    pagination: {
      page: 0,
      size: 20,
      totalElements: 8,
      totalPages: 1,
      last: true,
    },
  };

const adminUsers: PageDto<UserSummaryDto> = {
  content: [
    {
      id: 9,
      fullName: 'Mira Shah',
      email: 'mira@example.test',
      role: 'CUSTOMER',
      enabled: true,
      createdAt: '2026-02-12T00:00:00Z',
    },
    {
      id: 10,
      fullName: 'Arun Nair',
      email: 'arun@example.test',
      role: 'CUSTOMER',
      enabled: true,
      createdAt: '2026-03-04T00:00:00Z',
    },
  ],
  pagination: {
    page: 0,
    size: 20,
    totalElements: 5,
    totalPages: 1,
    last: true,
  },
};

const adminCoupons: PageDto<CouponDto> = {
  content: [
    {
      id: 31,
      code: 'WELCOME10',
      description: 'Welcome discount',
      discountType: 'PERCENTAGE',
      discountValue: 10,
      maxDiscountAmount: 500,
      minOrderSubtotal: 1000,
      usageLimit: 200,
      usedCount: 42,
      validFrom: '2026-01-01T00:00:00Z',
      validUntil: '2027-01-01T00:00:00Z',
      active: true,
      createdAt: '2026-01-01T00:00:00Z',
    },
  ],
  pagination: {
    page: 0,
    size: 20,
    totalElements: 1,
    totalPages: 1,
    last: true,
  },
};

const adminReturns: PageDto<ReturnRequestDto> = {
  content: [
    {
      id: 51,
      returnNumber: 'RET-2026-0051',
      orderId: 701,
      orderNumber: 'ML-2026-0701',
      customerName: 'Mira Shah',
      returnType: 'REFUND',
      status: 'REQUESTED',
      reason: 'Item arrived damaged',
      refundAmount: 1499,
      restocked: false,
      items: [
        {
          orderItemId: 101,
          productId: 16,
          productTitle: 'Tri-Ply Steel Kadai',
          sku: 'ML-KIT-016',
          quantity: 1,
          refundAmount: 1499,
        },
      ],
      createdAt: '2026-12-07T10:00:00Z',
    },
  ],
  pagination: {
    page: 0,
    size: 20,
    totalElements: 1,
    totalPages: 1,
    last: true,
  },
};

const adminReviews: PageDto<AdminReviewDto> = {
  content: [
    {
      id: 301,
      productId: 16,
      productTitle: 'Tri-Ply Steel Kadai',
      userId: 9,
      authorName: 'Mira S.',
      rating: 5,
      title: 'Even heat and easy to clean',
      comment:
        'The kadai heats evenly and the handles stay comfortable while cooking.',
      verifiedPurchase: true,
      hidden: false,
      createdAt: '2026-11-29T08:00:00Z',
    },
  ],
  pagination: {
    page: 0,
    size: 20,
    totalElements: 1,
    totalPages: 1,
    last: true,
  },
};

const adminTickets: PageDto<SupportTicketDto> = {
  content: [
    {
      id: 81,
      ticketNumber: 'SUP-2026-0081',
      userId: 9,
      customerName: 'Mira Shah',
      orderId: 701,
      orderNumber: 'ML-2026-0701',
      category: 'DELIVERY_DELAY',
      priority: 'HIGH',
      status: 'OPEN',
      subject: 'Delivery update needed',
      createdAt: '2026-12-07T08:00:00Z',
      updatedAt: '2026-12-07T09:15:00Z',
    },
  ],
  pagination: {
    page: 0,
    size: 20,
    totalElements: 1,
    totalPages: 1,
    last: true,
  },
};

const inventory: PageDto<InventoryAdjustmentDto> = {
  content: [
    {
      id: 91,
      productId: 17,
      productTitle: 'Cast Iron Cookware Set',
      sku: 'ML-KIT-017',
      actorUserId: 2,
      actorName: 'Marketlane operator',
      reasonCode: 'RESTOCK',
      quantityDelta: 8,
      previousQuantity: 2,
      newQuantity: 10,
      note: 'Inbound delivery checked',
      createdAt: '2026-12-05T08:30:00Z',
    },
  ],
  pagination: {
    page: 0,
    size: 20,
    totalElements: 1,
    totalPages: 1,
    last: true,
  },
};

const productReviews: readonly ReviewDto[] = [
  {
    id: 301,
    productId: 16,
    userId: 9,
    authorName: 'Mira S.',
    rating: 5,
    title: 'Even heat and easy to clean',
    comment:
      'The kadai heats evenly and the handles stay comfortable while cooking.',
    verifiedPurchase: true,
    createdAt: '2026-11-29T08:00:00Z',
  },
  {
    id: 302,
    productId: 16,
    userId: 10,
    authorName: 'Arun K.',
    rating: 4,
    title: 'A useful everyday pan',
    comment: 'Good weight and finish. It fits well on a standard home burner.',
    verifiedPurchase: true,
    createdAt: '2026-11-21T08:00:00Z',
  },
  {
    id: 303,
    productId: 16,
    userId: 11,
    authorName: 'Leena R.',
    rating: 3,
    title: 'Solid, with a learning curve',
    comment: 'It works well once the heat is adjusted for the thicker base.',
    verifiedPurchase: false,
    createdAt: '2026-11-12T08:00:00Z',
  },
];

const productReviewPage: PageDto<ReviewDto> = {
  content: productReviews,
  pagination: {
    page: 0,
    size: 10,
    totalElements: 120,
    totalPages: 12,
    last: false,
  },
};

export async function installScreenshotFixtures(
  page: Page,
  seedAuth = true,
): Promise<void> {
  await page.addInitScript((shouldSeedAuth) => {
    if (!shouldSeedAuth) return;
    const selectedRole =
      sessionStorage.getItem('screenshot-role') === 'admin' ? 'admin' : 'buyer';
    const user =
      selectedRole === 'admin'
        ? {
            id: 2,
            fullName: 'Marketlane operator',
            email: 'operator@example.test',
            role: 'ADMIN',
            twoFactorEnabled: true,
            enabled: true,
            createdAt: '2026-01-01T00:00:00Z',
          }
        : {
            id: 1,
            fullName: 'Marketlane customer',
            email: 'customer@example.test',
            role: 'CUSTOMER',
            twoFactorEnabled: true,
            enabled: true,
            createdAt: '2026-01-01T00:00:00Z',
          };
    localStorage.setItem('amazon_mvp_access_token', 'screenshot-only-token');
    localStorage.setItem('amazon_mvp_refresh_token', 'screenshot-only-refresh');
    localStorage.setItem('amazon_mvp_user', JSON.stringify(user));
  }, seedAuth);

  await page.route('**/api/v1/**', async (route) => {
    const requestUrl = new URL(route.request().url());
    const path = requestUrl.pathname.replace('/api/v1', '');
    let data: unknown;

    if (path === '/auth/me') data = buyer;
    else if (path === '/cart') data = emptyCart;
    else if (path === '/wishlist') data = [];
    else if (path === '/addresses') data = [sampleAddress];
    else if (path === '/products/categories') data = categories;
    else if (path === '/products/suggest') {
      const query = (requestUrl.searchParams.get('q') ?? '').toLowerCase();
      data = products
        .filter((product) => product.title.toLowerCase().includes(query))
        .slice(0, 5);
    } else if (path === '/products') {
      const query = (requestUrl.searchParams.get('q') ?? '').toLowerCase();
      const categoryId = Number(requestUrl.searchParams.get('categoryId'));
      const minPrice = Number(requestUrl.searchParams.get('minPrice'));
      const maxPrice = Number(requestUrl.searchParams.get('maxPrice'));
      const minRating = Number(requestUrl.searchParams.get('minRating'));
      const minDiscount = Number(
        requestUrl.searchParams.get('minDiscountPercent'),
      );
      const inStockOnly = requestUrl.searchParams.get('inStockOnly') === 'true';
      const category = categories.find((item) => item.id === categoryId);
      const filtered = products.filter(
        (product) =>
          (!query ||
            product.title.toLowerCase().includes(query) ||
            product.brand?.toLowerCase().includes(query)) &&
          (!category || product.categoryName === category.name) &&
          (!requestUrl.searchParams.has('minPrice') ||
            product.price >= minPrice) &&
          (!requestUrl.searchParams.has('maxPrice') ||
            product.price <= maxPrice) &&
          (!requestUrl.searchParams.has('minRating') ||
            product.averageRating >= minRating) &&
          (!requestUrl.searchParams.has('minDiscountPercent') ||
            product.discountPercent >= minDiscount) &&
          (!inStockOnly || product.availableStockQuantity > 0),
      );
      const page = Number(requestUrl.searchParams.get('page') ?? 0);
      const size = Number(requestUrl.searchParams.get('size') ?? 12);
      data = {
        content: filtered.slice(page * size, (page + 1) * size),
        pagination: {
          page,
          size,
          totalElements: filtered.length,
          totalPages: Math.ceil(filtered.length / size),
          last: page + 1 >= Math.ceil(filtered.length / size),
        },
      } satisfies PageDto<ProductSummaryDto>;
    } else if (/^\/products\/\d+\/reviews$/.test(path))
      data = productReviewPage;
    else if (/^\/products\/\d+$/.test(path)) data = productDetail;
    else if (path === '/payments/config') data = paymentConfig;
    else if (path === '/admin/dashboard') data = dashboard;
    else if (path === '/admin/dashboard/analytics') data = analytics;
    else if (path === '/admin/categories') data = categories;
    else if (path === '/admin/products') {
      const page = Number(requestUrl.searchParams.get('page') ?? 0);
      const size = Number(requestUrl.searchParams.get('size') ?? 50);
      const active = requestUrl.searchParams.get('active');
      const filtered = adminProducts.filter(
        (product) => active === null || String(product.active) === active,
      );
      data = {
        content: filtered.slice(page * size, (page + 1) * size),
        pagination: {
          page,
          size,
          totalElements: filtered.length,
          totalPages: Math.ceil(filtered.length / size),
          last: page + 1 >= Math.ceil(filtered.length / size),
        },
      } satisfies PageDto<ProductDto>;
    } else if (path === '/admin/orders') data = adminOrders;
    else if (path === '/admin/users') data = adminUsers;
    else if (path === '/admin/coupons') data = adminCoupons;
    else if (path === '/admin/returns') data = adminReturns;
    else if (path === '/admin/reviews') data = adminReviews;
    else if (path === '/admin/tickets') data = adminTickets;
    else if (path === '/admin/inventory-adjustments') data = inventory;
    else if (path === '/orders') data = sampleOrders;
    else if (/^\/orders\/\d+$/.test(path)) data = sampleOrderDetail;
    else if (
      path.startsWith('/admin/') ||
      path === '/returns' ||
      path === '/tickets' ||
      path === '/users/me/notifications'
    )
      data = emptyPage;
    else if (path === '/orders/quote')
      data = {
        subtotal: 3898,
        gstAmount: 701.64,
        shippingFee: 0,
        discountAmount: 0,
        grandTotal: 4599.64,
      };
    else {
      await route.continue();
      return;
    }

    const response: ApiResponseDto<unknown> = {
      success: true,
      status: 200,
      message: 'Screenshot fixture',
      timestamp: new Date().toISOString(),
      data,
    };
    await route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify(response),
    });
  });
}

export async function seedScreenshotUser(
  page: Page,
  role: 'buyer' | 'admin',
): Promise<void> {
  const user =
    role === 'admin'
      ? {
          id: 2,
          fullName: 'Marketlane operator',
          email: 'operator@example.test',
          role: 'ADMIN',
          twoFactorEnabled: true,
          enabled: true,
          createdAt: '2026-01-01T00:00:00Z',
        }
      : buyer;
  await page.evaluate((value) => {
    localStorage.setItem('amazon_mvp_access_token', 'screenshot-only-token');
    localStorage.setItem('amazon_mvp_refresh_token', 'screenshot-only-refresh');
    localStorage.setItem('amazon_mvp_user', JSON.stringify(value));
  }, user);
}

export async function selectScreenshotRole(
  page: Page,
  role: 'buyer' | 'admin',
): Promise<void> {
  await page.evaluate(
    (value) => sessionStorage.setItem('screenshot-role', value),
    role,
  );
}
