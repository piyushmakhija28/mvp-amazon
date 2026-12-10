package com.amazon.mvp.service.impl;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class RazorpayGatewayClientTest {

    @Test
    void shouldRejectCleartextRazorpayCredentialsToNonLoopbackHosts() {
        assertThatThrownBy(() -> new RazorpayGatewayClient(
                        "http://gateway.example.test/v1", "rzp_test_id", "key-secret", "webhook-secret"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("must use HTTPS");
    }

    @Test
    void shouldAllowLoopbackHttpForLocalProviderIntegrationTests() {
        assertThatCode(() -> new RazorpayGatewayClient(
                        "http://127.0.0.1:8080/v1", "rzp_test_id", "key-secret", "webhook-secret"))
                .doesNotThrowAnyException();
    }

    @Test
    void shouldRejectEnabledProviderWithoutSecrets() {
        assertThatThrownBy(() -> new RazorpayGatewayClient(
                        "https://api.razorpay.com/v1", "", "key-secret", "webhook-secret"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("required when enabled");
    }
}
