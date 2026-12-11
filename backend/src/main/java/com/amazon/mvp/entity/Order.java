package com.amazon.mvp.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import com.amazon.mvp.enums.OrderStatus;
import java.io.Serializable;
import jakarta.persistence.Entity;
import org.hibernate.annotations.DynamicInsert;
import org.hibernate.annotations.DynamicUpdate;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Persistent customer order entity containing totals, GST breakdown, shipping address snapshot, and line items.
 */
@Entity
@DynamicInsert
@DynamicUpdate
@Table(name = "orders")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Order extends BaseAuditEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_number", nullable = false, unique = true, length = 40)
    private String orderNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private OrderStatus status = OrderStatus.PAYMENT_PENDING;

    @Column(name = "subtotal", nullable = false, precision = 16, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "cgst_amount", nullable = false, precision = 16, scale = 2)
    private BigDecimal cgstAmount;

    @Column(name = "sgst_amount", nullable = false, precision = 16, scale = 2)
    private BigDecimal sgstAmount;

    @Column(name = "igst_amount", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal igstAmount = BigDecimal.ZERO;

    @Column(name = "shipping_fee", nullable = false, precision = 16, scale = 2)
    private BigDecimal shippingFee;

    @Column(name = "grand_total", nullable = false, precision = 16, scale = 2)
    private BigDecimal grandTotal;

    @Column(name = "coupon_code", length = 40)
    private String couponCode;

    @Column(name = "discount_amount", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(name = "shipping_full_name", nullable = false, length = 100)
    private String shippingFullName;

    @Column(name = "shipping_phone", nullable = false, length = 20)
    private String shippingPhone;

    @Column(name = "shipping_line1", nullable = false, length = 255)
    private String shippingLine1;

    @Column(name = "shipping_line2", length = 255)
    private String shippingLine2;

    @Column(name = "shipping_city", nullable = false, length = 100)
    private String shippingCity;

    @Column(name = "shipping_state", nullable = false, length = 100)
    private String shippingState;

    @Column(name = "shipping_postal_code", nullable = false, length = 20)
    private String shippingPostalCode;

    @Column(name = "shipping_country", nullable = false, length = 100)
    private String shippingCountry;

    @Column(name = "delivery_notes", length = 500)
    private String deliveryNotes;

    @Column(name = "status_note", length = 500)
    private String statusNote;

    @Column(name = "invoice_number", unique = true, length = 40)
    private String invoiceNumber;

    @Column(name = "shipping_carrier", length = 80)
    private String shippingCarrier;

    @Column(name = "tracking_number", length = 100)
    private String trackingNumber;

    @Column(name = "tracking_url", length = 500)
    private String trackingUrl;

    @Column(name = "shipped_at")
    private LocalDateTime shippedAt;

    @Column(name = "delivered_at")
    private LocalDateTime deliveredAt;

    /** Deadline for the active inventory hold while this order awaits payment. */
    @Column(name = "inventory_reservation_expires_at")
    private LocalDateTime inventoryReservationExpiresAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    @Builder.Default
    private List<OrderItem> items = new ArrayList<>();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("changedAt ASC")
    @Builder.Default
    private List<OrderTimeline> timeline = new ArrayList<>();

    /**
     * Adds a line item to this order and sets the bidirectional association.
     *
     * @param item order line item
     */
    public void addItem(OrderItem item) {
        items.add(item);
        item.setOrder(this);
    }

    /**
     * Appends a lifecycle status transition entry to this order's timeline.
     *
     * @param entry timeline entry
     */
    public void addTimelineEntry(OrderTimeline entry) {
        timeline.add(entry);
        entry.setOrder(this);
    }

    /** Changes order status and appends the durable audit event as one aggregate operation. */
    public void transitionTo(OrderStatus nextStatus, String note) {
        this.status = nextStatus;
        this.statusNote = note;
        addTimelineEntry(OrderTimeline.builder()
                .status(nextStatus)
                .note(note)
                .changedAt(LocalDateTime.now())
                .build());
    }
}
