package com.amazon.mvp.service.impl;

import com.amazon.mvp.constants.ServiceMessageConstants;
import com.amazon.mvp.dto.AdminDashboardDto;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.CodCollectionDto;
import com.amazon.mvp.dto.OrderDto;
import com.amazon.mvp.dto.OrderSummaryDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.dto.ProductDto;
import com.amazon.mvp.dto.ProductSummaryDto;
import com.amazon.mvp.dto.UserDto;
import com.amazon.mvp.dto.UserSummaryDto;
import com.amazon.mvp.entity.Category;
import com.amazon.mvp.entity.CodCollectionEvent;
import com.amazon.mvp.entity.Order;
import com.amazon.mvp.entity.PaymentTransaction;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.OrderStatus;
import com.amazon.mvp.enums.PaymentMethod;
import com.amazon.mvp.enums.PaymentStatus;
import com.amazon.mvp.enums.Role;
import com.amazon.mvp.exception.BadRequestException;
import com.amazon.mvp.exception.BusinessConflictException;
import com.amazon.mvp.exception.ResourceNotFoundException;
import com.amazon.mvp.form.OrderStatusUpdateForm;
import com.amazon.mvp.form.CodCollectionForm;
import com.amazon.mvp.form.ProductCreateForm;
import com.amazon.mvp.form.ProductUpdateForm;
import com.amazon.mvp.form.UserRoleUpdateForm;
import com.amazon.mvp.repository.CategoryRepository;
import com.amazon.mvp.repository.OrderRepository;
import com.amazon.mvp.repository.ProductRepository;
import com.amazon.mvp.repository.UserRepository;
import com.amazon.mvp.repository.PaymentTransactionRepository;
import com.amazon.mvp.repository.CodCollectionEventRepository;
import com.amazon.mvp.service.AdminServices;
import com.amazon.mvp.service.OrderServices;
import com.amazon.mvp.service.ProductServices;
import com.amazon.mvp.security.SecurityUtils;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Service implementation providing store administrator dashboard KPIs, catalog management, and order fulfillment operations.
 */
@Service
class AdminServicesImpl extends AdminServiceHelper implements AdminServices {

    private final int requiredHsnDigits;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final CodCollectionEventRepository codCollectionEventRepository;
    private final ProductServices productServices;

    AdminServicesImpl(
            OrderRepository orderRepository,
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            UserRepository userRepository,
            PaymentTransactionRepository paymentTransactionRepository,
            CodCollectionEventRepository codCollectionEventRepository,
            OrderServices orderServices,
            ProductServices productServices,
            @Value("${app.invoice.required-hsn-digits:0}") int requiredHsnDigits) {
        super(orderRepository, productRepository, categoryRepository, userRepository, orderServices);
        this.requiredHsnDigits = requiredHsnDigits;
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.codCollectionEventRepository = codCollectionEventRepository;
        this.productServices = productServices;
    }

    @Override
    public ApiResponseDto<AdminDashboardDto> getDashboardStats() {
        BigDecimal totalRevenue = paymentTransactionRepository.sumCapturedPayments();
        long totalOrders = orderRepository.count();
        long pendingOrders = orderRepository.countByStatusIn(PENDING_STATUSES);
        long totalProducts = productRepository.countByActiveTrue();
        long lowStockProducts = productRepository.countActiveProductsWithAvailableStockAtMost(LOW_STOCK_THRESHOLD);
        List<ProductSummaryDto> lowStockProductList = productRepository.findActiveLowStockProducts(
                        LOW_STOCK_THRESHOLD, PageRequest.of(0, LOW_STOCK_DASHBOARD_LIMIT))
                .stream()
                .map(productServices::toSummaryDto)
                .toList();
        long totalUsers = userRepository.countByRole(Role.CUSTOMER);

        AdminDashboardDto dashboard = AdminDashboardDto.builder()
                .totalRevenue(totalRevenue != null ? totalRevenue : BigDecimal.ZERO)
                .totalOrders(totalOrders)
                .pendingOrders(pendingOrders)
                .totalProducts(totalProducts)
                .lowStockProducts(lowStockProducts)
                .lowStockProductList(lowStockProductList)
                .totalUsers(totalUsers)
                .build();
        return ApiResponseDto.ok(dashboard, ServiceMessageConstants.ADMIN_DASHBOARD_FETCHED, 200);
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<PageResponseDto<ProductDto>> listProducts(Boolean active, int page, int size) {
        Pageable pageable = PageRequest.of(
                Math.max(0, page),
                Math.min(Math.max(1, size), MAX_PAGE_SIZE),
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Specification<Product> specification = (root, query, criteriaBuilder) -> active == null
                ? criteriaBuilder.conjunction()
                : criteriaBuilder.equal(root.get("active"), active);
        Page<ProductDto> mapped = productRepository.findAll(specification, pageable).map(this::toProductDto);
        return ApiResponseDto.ok(PageResponseDto.from(mapped), ServiceMessageConstants.PRODUCTS_FETCHED, 200);
    }

    @Override
    @Transactional
    public ApiResponseDto<ProductDto> createProduct(ProductCreateForm form) {
        String normalizedHsnCode = normalizeOptionalHsnCode(form.getHsnCode());
        if (!HsnCodeRules.meetsSellerRequirement(normalizedHsnCode, requiredHsnDigits)) {
            throw new BadRequestException("HSN code with at least " + requiredHsnDigits
                    + " digits is required for products sold with tax invoices");
        }
        if (form.getPrice() != null && form.getMrp() != null && form.getMrp().compareTo(form.getPrice()) < 0) {
            throw new BadRequestException("MRP must be greater than or equal to price");
        }
        String normalizedSku = form.getSku().trim().toUpperCase();
        if (productRepository.existsBySkuIgnoreCase(normalizedSku)) {
            throw new BusinessConflictException("A product with SKU already exists: " + normalizedSku);
        }
        Category category = categoryRepository.findById(form.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + form.getCategoryId()));

        Product product = Product.builder()
                .sku(normalizedSku)
                .title(form.getTitle().trim())
                .brand(form.getBrand() != null ? form.getBrand().trim() : null)
                .description(form.getDescription().trim())
                .price(form.getPrice())
                .mrp(form.getMrp())
                .gstRatePercent(form.getGstRatePercent() != null ? form.getGstRatePercent() : new BigDecimal("18.00"))
                .hsnCode(normalizedHsnCode)
                .stockQuantity(form.getStockQuantity())
                .imageUrl(form.getImageUrl() != null ? form.getImageUrl().trim() : null)
                .galleryUrls(form.getGalleryUrls())
                .category(category)
                .primeEligible(form.getIsPrimeEligible() == null || form.getIsPrimeEligible())
                .active(true)
                .build();
        Product saved = productRepository.save(product);
        return ApiResponseDto.ok(toProductDto(saved), ServiceMessageConstants.PRODUCT_CREATED, 201);
    }

    @Override
    @Transactional
    public ApiResponseDto<ProductDto> updateProduct(Long productId, ProductUpdateForm form) {
        Product product = productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));

        BigDecimal effectivePrice = form.getPrice() != null ? form.getPrice() : product.getPrice();
        BigDecimal effectiveMrp = form.getMrp() != null ? form.getMrp() : product.getMrp();
        String effectiveHsnCode = form.getHsnCode() != null
                ? normalizeOptionalHsnCode(form.getHsnCode())
                : product.getHsnCode();
        if (!HsnCodeRules.meetsSellerRequirement(effectiveHsnCode, requiredHsnDigits)) {
            throw new BadRequestException("HSN code with at least " + requiredHsnDigits
                    + " digits is required for products sold with tax invoices");
        }
        if (effectiveMrp.compareTo(effectivePrice) < 0) {
            throw new BadRequestException("MRP must be greater than or equal to price");
        }

        if (form.getTitle() != null && !form.getTitle().isBlank()) {
            product.setTitle(form.getTitle().trim());
        }
        if (form.getBrand() != null) {
            product.setBrand(form.getBrand().trim());
        }
        if (form.getDescription() != null && !form.getDescription().isBlank()) {
            product.setDescription(form.getDescription().trim());
        }
        if (form.getPrice() != null) {
            product.setPrice(form.getPrice());
        }
        if (form.getMrp() != null) {
            product.setMrp(form.getMrp());
        }
        if (form.getGstRatePercent() != null) {
            product.setGstRatePercent(form.getGstRatePercent());
        }
        if (form.getHsnCode() != null) {
            product.setHsnCode(effectiveHsnCode);
        }
        if (form.getStockQuantity() != null) {
            if (form.getStockQuantity() < product.getReservedQuantity()) {
                throw new BusinessConflictException(
                        "On-hand stock cannot be reduced below the quantity reserved by pending orders");
            }
            product.setStockQuantity(form.getStockQuantity());
        }
        if (form.getCategoryId() != null) {
            Category category = categoryRepository.findById(form.getCategoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + form.getCategoryId()));
            product.setCategory(category);
        }
        if (form.getImageUrl() != null) {
            product.setImageUrl(form.getImageUrl().trim());
        }
        if (form.getGalleryUrls() != null) {
            product.setGalleryUrls(form.getGalleryUrls());
        }
        if (form.getIsPrimeEligible() != null) {
            product.setPrimeEligible(form.getIsPrimeEligible());
        }
        if (form.getActive() != null) {
            product.setActive(form.getActive());
        }

        Product saved = productRepository.save(product);
        return ApiResponseDto.ok(toProductDto(saved), ServiceMessageConstants.PRODUCT_UPDATED, 200);
    }

    private String normalizeOptionalHsnCode(String hsnCode) {
        if (hsnCode == null || hsnCode.isBlank()) {
            return null;
        }
        return hsnCode.trim();
    }

    @Override
    @Transactional
    public ApiResponseDto<Void> deleteProduct(Long productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        product.setActive(false);
        productRepository.save(product);
        return ApiResponseDto.ok(null, ServiceMessageConstants.PRODUCT_DELETED, 200);
    }

    @Override
    public ApiResponseDto<PageResponseDto<OrderSummaryDto>> listOrders(OrderStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), MAX_PAGE_SIZE));
        Page<Order> orderPage = status != null
                ? orderRepository.findByStatusOrderByCreatedAtDescIdDesc(status, pageable)
                : orderRepository.findAllByOrderByCreatedAtDescIdDesc(pageable);
        Page<OrderSummaryDto> mapped = orderServices.toOrderSummaryDtos(orderPage);
        return ApiResponseDto.ok(PageResponseDto.from(mapped), ServiceMessageConstants.ORDERS_FETCHED, 200);
    }

    @Override
    public ApiResponseDto<OrderDto> updateOrderStatus(Long orderId, OrderStatusUpdateForm form) {
        return orderServices.updateOrderStatus(orderId, form);
    }

    @Override
    @Transactional(rollbackFor = DataAccessException.class, propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public ApiResponseDto<CodCollectionDto> recordCodCollection(Long orderId, CodCollectionForm form) {
        if (orderId == null || orderId <= 0) {
            throw new BadRequestException("Order ID must be positive");
        }

        // Lock order before payment to match checkout, cancellation, and webhook lock ordering.
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
        if (order.getStatus() != OrderStatus.DELIVERED) {
            throw new BusinessConflictException("COD collection can only be recorded after delivery");
        }

        List<PaymentTransaction> candidates = paymentTransactionRepository.findByOrderIdAndStatusInForUpdate(
                orderId, List.of(PaymentStatus.COLLECTION_PENDING, PaymentStatus.COLLECTED));
        List<PaymentTransaction> codPayments = candidates.stream()
                .filter(payment -> payment.getPaymentMethod() == PaymentMethod.COD)
                .toList();
        if (codPayments.isEmpty()) {
            throw new BusinessConflictException("Delivered order has no COD collection pending");
        }
        if (codPayments.size() > 1) {
            throw new BusinessConflictException("Multiple COD transactions require manual reconciliation");
        }

        PaymentTransaction payment = codPayments.getFirst();
        String reference = normalizeCollectionReference(form.getReference());
        var existing = codCollectionEventRepository.findByPaymentTransaction_Id(payment.getId());
        if (existing.isPresent()) {
            CodCollectionEvent event = existing.get();
            if (payment.getStatus() != PaymentStatus.COLLECTED
                    || !Objects.equals(event.getReference(), reference)) {
                throw new BusinessConflictException(
                        "COD collection is already recorded with a different reference");
            }
            return ApiResponseDto.ok(toCodCollectionDto(event),
                    ServiceMessageConstants.COD_COLLECTION_ALREADY_RECORDED, 200);
        }
        if (payment.getStatus() != PaymentStatus.COLLECTION_PENDING) {
            throw new BusinessConflictException("COD payment is not awaiting collection");
        }

        User administrator = SecurityUtils.getCurrentUser();
        if (administrator.getRole() != Role.ADMIN) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Only administrators can record COD collection");
        }
        LocalDateTime collectedAt = LocalDateTime.now();
        CodCollectionEvent event = CodCollectionEvent.builder()
                .paymentTransaction(payment)
                .collectedBy(administrator)
                .collectedAt(collectedAt)
                .reference(reference)
                .build();
        CodCollectionEvent savedEvent = codCollectionEventRepository.save(event);
        payment.setStatus(PaymentStatus.COLLECTED);
        payment.setProcessedAt(collectedAt);
        payment.setFailureReason(null);
        paymentTransactionRepository.save(payment);
        return ApiResponseDto.ok(toCodCollectionDto(savedEvent),
                ServiceMessageConstants.COD_COLLECTION_RECORDED, 201);
    }

    private String normalizeCollectionReference(String reference) {
        if (reference == null || reference.isBlank()) {
            return null;
        }
        return reference.trim();
    }

    private CodCollectionDto toCodCollectionDto(CodCollectionEvent event) {
        PaymentTransaction payment = event.getPaymentTransaction();
        Order order = payment.getOrder();
        User collector = event.getCollectedBy();
        return CodCollectionDto.builder()
                .orderId(order.getId())
                .orderNumber(order.getOrderNumber())
                .transactionId(payment.getTransactionId())
                .amount(payment.getAmount())
                .currency(payment.getCurrency())
                .collectedByUserId(collector.getId())
                .collectedByName(collector.getFullName())
                .collectedByEmail(collector.getEmail())
                .collectedAt(event.getCollectedAt())
                .reference(event.getReference())
                .build();
    }

    @Override
    public ApiResponseDto<PageResponseDto<UserSummaryDto>> listUsers(int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), MAX_PAGE_SIZE));
        Page<UserSummaryDto> mapped = userRepository.findAllByOrderByCreatedAtDescIdDesc(pageable)
                .map(user -> UserSummaryDto.builder()
                        .id(user.getId())
                        .fullName(user.getFullName())
                        .email(user.getEmail())
                        .role(user.getRole())
                        .enabled(user.isEnabled())
                        .build());
        return ApiResponseDto.ok(PageResponseDto.from(mapped), ServiceMessageConstants.ADMIN_USERS_FETCHED, 200);
    }

    @Override
    @Transactional
    public ApiResponseDto<UserDto> updateUserRole(Long userId, UserRoleUpdateForm form) {
        User currentAdmin = SecurityUtils.getCurrentUser();
        List<User> lockedAdmins = userRepository.findByRoleForUpdate(Role.ADMIN);
        boolean currentAdminStillEnabled = lockedAdmins.stream()
                .anyMatch(admin -> admin.getId().equals(currentAdmin.getId()) && admin.isEnabled());
        if (!currentAdminStillEnabled) {
            throw new BusinessConflictException("Only an enabled administrator can manage user roles");
        }
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        boolean disablingSelf = Boolean.FALSE.equals(form.getEnabled());
        boolean demotingSelf = form.getRole() != Role.ADMIN;
        if (user.getId().equals(currentAdmin.getId()) && (disablingSelf || demotingSelf)) {
            throw new BusinessConflictException("Administrators cannot disable or demote their own account");
        }
        boolean removesEnabledAdmin = user.getRole() == Role.ADMIN && user.isEnabled()
                && (form.getRole() != Role.ADMIN || Boolean.FALSE.equals(form.getEnabled()));
        long enabledAdminCount = lockedAdmins.stream().filter(User::isEnabled).count();
        if (removesEnabledAdmin && enabledAdminCount <= 1) {
            throw new BusinessConflictException("At least one enabled administrator must remain");
        }
        user.setRole(form.getRole());
        if (form.getEnabled() != null) {
            user.setEnabled(form.getEnabled());
        }
        User saved = userRepository.save(user);
        UserDto dto = UserDto.builder()
                .id(saved.getId())
                .fullName(saved.getFullName())
                .email(saved.getEmail())
                .phone(saved.getPhone())
                .role(saved.getRole())
                .twoFactorEnabled(saved.isTwoFactorEnabled())
                .enabled(saved.isEnabled())
                .createdAt(saved.getCreatedAt())
                .build();
        return ApiResponseDto.ok(dto, ServiceMessageConstants.ADMIN_USER_UPDATED, 200);
    }
}
