package com.amazon.mvp.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.InvoiceDto;
import com.amazon.mvp.dto.OrderItemDto;
import com.amazon.mvp.entity.Order;
import com.amazon.mvp.entity.OrderItem;
import com.amazon.mvp.entity.Invoice;
import com.amazon.mvp.entity.InvoiceLine;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.OrderStatus;
import com.amazon.mvp.enums.Role;
import com.amazon.mvp.exception.BusinessConflictException;
import com.amazon.mvp.repository.OrderRepository;
import com.amazon.mvp.security.CustomUserDetails;
import com.amazon.mvp.service.InvoiceServices.GeneratedInvoicePdf;
import com.amazon.mvp.service.OrderServices;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.ArrayList;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Triad unit tests for {@link InvoiceServicesImpl} verifying GST invoice metadata and OpenPDF binary generation.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InvoiceServicesImpl Unit Tests")
class InvoiceServicesImplUnitTest {

    @Mock
    private OrderServices orderServices;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private InvoiceIssuanceService invoiceIssuanceService;

    private InvoiceServicesImpl invoiceService;
    private User customer;
    private Order eligibleOrder;

    /**
     * Initializes the invoice service, authenticated customer, and eligible order fixture before each test.
     */
    @BeforeEach
    void setUp() {
        invoiceService = new InvoiceServicesImpl(orderServices, orderRepository, invoiceIssuanceService);

        customer = User.builder().id(1L).fullName("Sonia").email("sonia@example.com").role(Role.CUSTOMER).enabled(true).build();
        Product product = Product.builder().id(10L).sku("SKU-10").title("Fire TV Stick").build();
        OrderItem item = OrderItem.builder()
                .id(1L)
                .product(product)
                .productTitle("Fire TV Stick")
                .sku("SKU-10")
                .quantity(1)
                .unitPrice(new BigDecimal("3999.00"))
                .taxableAmount(new BigDecimal("3999.00"))
                .gstRatePercent(new BigDecimal("18.00"))
                .hsnCode("85183000")
                    .cgstRatePercent(new BigDecimal("9.00"))
                    .sgstRatePercent(new BigDecimal("9.00"))
                    .igstRatePercent(BigDecimal.ZERO)
                .gstAmount(new BigDecimal("719.82"))
                .cgstAmount(new BigDecimal("359.91"))
                .sgstAmount(new BigDecimal("359.91"))
                .igstAmount(BigDecimal.ZERO)
                .lineTotal(new BigDecimal("4718.82"))
                .build();

        eligibleOrder = Order.builder()
                .id(200L)
                .orderNumber("AMZ-2026-200")
                .user(customer)
                .status(OrderStatus.PAID)
                .shippingFullName("Sonia")
                .shippingPhone("9876543210")
                .shippingLine1("10 MG Road")
                .shippingCity("Bengaluru")
                .shippingState("Karnataka")
                .shippingPostalCode("560001")
                .shippingCountry("India")
                .subtotal(new BigDecimal("3999.00"))
                .cgstAmount(new BigDecimal("359.91"))
                .sgstAmount(new BigDecimal("359.91"))
                .shippingFee(new BigDecimal("0.00"))
                .grandTotal(new BigDecimal("4718.82"))
                .invoiceNumber("INV-AMZ-2026-200")
                .items(List.of(item))
                .build();

        org.mockito.Mockito.lenient().when(orderServices.getOrderEntityForUser(200L, customer)).thenReturn(eligibleOrder);
        org.mockito.Mockito.lenient().when(orderRepository.findByIdForUpdate(200L)).thenReturn(Optional.of(eligibleOrder));
        org.mockito.Mockito.lenient().when(invoiceIssuanceService.findExistingFor(200L)).thenReturn(Optional.empty());
        org.mockito.Mockito.lenient().when(invoiceIssuanceService.issueFor(eligibleOrder)).thenAnswer(invocation -> {
            if (eligibleOrder.getInvoiceNumber() == null || eligibleOrder.getInvoiceNumber().isBlank()) {
                eligibleOrder.setInvoiceNumber("INV-" + eligibleOrder.getOrderNumber());
            }
            Invoice invoice = Invoice.builder()
                    .id(1L)
                    .invoiceNumber(eligibleOrder.getInvoiceNumber())
                    .order(eligibleOrder)
                    .gstin("29AABCA1234F1Z5")
                    .sellerName("Amazon MVP Retail India Pvt. Ltd.")
                    .sellerAddress("Bengaluru, Karnataka 560055")
                    .buyerName(eligibleOrder.getShippingFullName())
                    .buyerPhone(eligibleOrder.getShippingPhone())
                    .shippingAddress("10 MG Road, Bengaluru, Karnataka - 560001, India")
                    .placeOfSupply("Karnataka")
                    .subtotal(eligibleOrder.getSubtotal())
                    .cgstAmount(eligibleOrder.getCgstAmount())
                    .sgstAmount(eligibleOrder.getSgstAmount())
                    .igstAmount(BigDecimal.ZERO)
                    .shippingFee(eligibleOrder.getShippingFee())
                    .grandTotal(eligibleOrder.getGrandTotal())
                    .issuedAt(LocalDateTime.now())
                    .lines(new ArrayList<>())
                    .build();
            OrderItem source = eligibleOrder.getItems().get(0);
            invoice.addLine(InvoiceLine.builder()
                    .id(1L)
                    .productId(source.getProduct().getId())
                    .productTitle(source.getProductTitle())
                    .sku(source.getSku())
                    .quantity(source.getQuantity())
                    .unitPrice(source.getUnitPrice())
                    .taxableAmount(source.getTaxableAmount())
                    .gstRatePercent(source.getGstRatePercent())
                    .cgstRatePercent(source.getCgstRatePercent())
                    .sgstRatePercent(source.getSgstRatePercent())
                    .igstRatePercent(source.getIgstRatePercent())
                    .hsnCode(source.getHsnCode())
                    .gstAmount(source.getGstAmount())
                    .cgstAmount(source.getCgstAmount())
                    .sgstAmount(source.getSgstAmount())
                    .igstAmount(source.getIgstAmount())
                    .lineTotal(source.getLineTotal())
                    .build());
            return invoice;
        });

        CustomUserDetails details = new CustomUserDetails(customer);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities()));
    }

    /**
     * Clears the Spring Security context after each test.
     */
    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    /**
     * Verifies generateInvoicePdf produces a real OpenPDF byte array starting with the %PDF- header.
     */
    @Test
    @DisplayName("should generate valid OpenPDF byte array starting with %PDF-")
    void shouldGenerateValidOpenPdfBytes() {
        OrderItemDto itemDto = OrderItemDto.builder()
                .id(1L)
                .productId(10L)
                .productTitle("Fire TV Stick")
                .sku("SKU-10")
                .quantity(1)
                .unitPrice(new BigDecimal("3999.00"))
                .gstAmount(new BigDecimal("719.82"))
                .lineTotal(new BigDecimal("4718.82"))
                .build();

        GeneratedInvoicePdf generated = invoiceService.generateInvoicePdf(200L);

        assertThat(generated.orderNumber()).isEqualTo("AMZ-2026-200");
        assertThat(generated.content()).isNotEmpty();
        String header = new String(generated.content(), 0, 5, StandardCharsets.US_ASCII);
        assertThat(header).isEqualTo("%PDF-");
    }

    /**
     * Verifies getInvoiceSummary assigns an invoice number when missing on an eligible order.
     */
    @Test
    @DisplayName("should assign invoice number if absent and return InvoiceDto")
    void shouldAssignInvoiceNumberIfAbsent() {
        eligibleOrder.setInvoiceNumber(null);
        ApiResponseDto<InvoiceDto> response = invoiceService.getInvoiceSummary(200L);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getData().getInvoiceNumber()).isEqualTo("INV-AMZ-2026-200");
        assertThat(response.getData().getGstin()).isEqualTo("29AABCA1234F1Z5");
    }

    /**
     * Verifies requesting an invoice for a PAYMENT_PENDING order throws BusinessConflictException.
     */
    @Test
    @DisplayName("should throw BusinessConflictException when order is not invoice eligible")
    void shouldThrowConflictWhenOrderNotInvoiceEligible() {
        eligibleOrder.setStatus(OrderStatus.PAYMENT_PENDING);
        assertThatThrownBy(() -> invoiceService.generateInvoicePdf(200L))
                .isInstanceOf(BusinessConflictException.class)
                .hasMessageContaining("only available");
    }
}
