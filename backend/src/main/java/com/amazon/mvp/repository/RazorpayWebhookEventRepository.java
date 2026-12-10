package com.amazon.mvp.repository;

import com.amazon.mvp.entity.RazorpayWebhookEvent;
import org.springframework.data.jpa.repository.JpaRepository;

/** Persistence for verified provider event idempotency. */
public interface RazorpayWebhookEventRepository extends JpaRepository<RazorpayWebhookEvent, String> {}
