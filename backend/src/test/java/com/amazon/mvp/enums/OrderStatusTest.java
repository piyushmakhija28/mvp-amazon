package com.amazon.mvp.enums;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Order status lifecycle")
class OrderStatusTest {

    private static final Set<String> ALLOWED_TRANSITIONS = Set.of(
            "PLACED->PAYMENT_PENDING", "PLACED->CANCELLED",
            "PAYMENT_PENDING->CANCELLED",
            "PAID->CONFIRMED", "PAID->CANCELLED",
            "CONFIRMED->SHIPPED", "CONFIRMED->CANCELLED",
            "SHIPPED->DELIVERED");

    @Test
    @DisplayName("should allow only the declared transitions for every source and target status")
    void shouldEnforceEveryLifecycleTransitionPair() {
        for (OrderStatus source : OrderStatus.values()) {
            for (OrderStatus target : OrderStatus.values()) {
                String transition = source.name() + "->" + target.name();
                assertThat(source.canTransitionTo(target))
                        .as("transition %s", transition)
                        .isEqualTo(ALLOWED_TRANSITIONS.contains(transition));
            }
        }
        for (OrderStatus source : OrderStatus.values()) {
            assertThat(source.canTransitionTo(null)).as("null target from %s", source).isFalse();
        }
    }
}
