package com.amazon.mvp.entity;

import jakarta.persistence.Column;
import java.io.Serializable;
import jakarta.persistence.Entity;
import org.hibernate.annotations.DynamicInsert;
import org.hibernate.annotations.DynamicUpdate;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Persistent line item belonging to a customer order with snapshotted product details and GST.
 */
@Entity
@DynamicInsert
@DynamicUpdate
@Table(name = "order_items")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderItem extends BaseAuditEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "product_title", nullable = false, length = 255)
    private String productTitle;

    @Column(name = "sku", nullable = false, length = 64)
    private String sku;

    @Column(name = "image_url", columnDefinition = "TEXT")
    private String imageUrl;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "taxable_amount", nullable = false, precision = 16, scale = 2)
    private BigDecimal taxableAmount;

    @Column(name = "gst_rate_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal gstRatePercent;

    @Column(name = "hsn_code", length = 16)
    private String hsnCode;

    @Column(name = "cgst_rate_percent", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal cgstRatePercent = BigDecimal.ZERO;

    @Column(name = "sgst_rate_percent", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal sgstRatePercent = BigDecimal.ZERO;

    @Column(name = "igst_rate_percent", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal igstRatePercent = BigDecimal.ZERO;

    @Column(name = "gst_amount", nullable = false, precision = 16, scale = 2)
    private BigDecimal gstAmount;

    @Column(name = "cgst_amount", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal cgstAmount = BigDecimal.ZERO;

    @Column(name = "sgst_amount", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal sgstAmount = BigDecimal.ZERO;

    @Column(name = "igst_amount", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal igstAmount = BigDecimal.ZERO;

    @Column(name = "line_total", nullable = false, precision = 16, scale = 2)
    private BigDecimal lineTotal;
}
