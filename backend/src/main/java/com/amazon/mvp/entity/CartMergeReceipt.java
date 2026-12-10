package com.amazon.mvp.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Durable receipt preventing a retried guest-cart merge from incrementing quantities twice. */
@Entity
@Table(name = "cart_merge_receipts", uniqueConstraints =
        @UniqueConstraint(name = "uk_cart_merge_user_key", columnNames = {"user_id", "merge_id"}))
@Getter
@NoArgsConstructor
public class CartMergeReceipt extends BaseAuditEntity {

    @Id
    @Column(name = "id", nullable = false, length = 64)
    private String id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "merge_id", nullable = false, length = 36)
    private String mergeId;

    public CartMergeReceipt(User user, String mergeId) {
        this.id = user.getId() + ":" + mergeId;
        this.user = user;
        this.mergeId = UUID.fromString(mergeId).toString();
    }
}
