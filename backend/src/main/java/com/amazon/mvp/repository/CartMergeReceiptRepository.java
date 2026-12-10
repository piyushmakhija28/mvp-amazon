package com.amazon.mvp.repository;

import com.amazon.mvp.entity.CartMergeReceipt;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CartMergeReceiptRepository extends JpaRepository<CartMergeReceipt, String> {
}
