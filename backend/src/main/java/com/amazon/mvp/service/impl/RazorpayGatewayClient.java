package com.amazon.mvp.service.impl;

import com.amazon.mvp.exception.PaymentProviderUnavailableException;
import com.amazon.mvp.service.RazorpayGateway;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Razorpay Orders/Payments API client. Credentials remain server-side and are read from deployment config. */
@Component
@ConditionalOnProperty(prefix = "app.payment.razorpay", name = "enabled", havingValue = "true")
class RazorpayGatewayClient implements RazorpayGateway {

    private static final String HMAC_ALGORITHM = "HmacSHA256";

    private final RestClient client;
    private final String keyId;
    private final String keySecret;
    private final String webhookSecret;

    RazorpayGatewayClient(
            @Value("${app.payment.razorpay.api-base-url:https://api.razorpay.com/v1}") String apiBaseUrl,
            @Value("${app.payment.razorpay.key-id}") String keyId,
            @Value("${app.payment.razorpay.key-secret}") String keySecret,
            @Value("${app.payment.razorpay.webhook-secret}") String webhookSecret) {
        if (keyId.isBlank() || keySecret.isBlank() || webhookSecret.isBlank()) {
            throw new IllegalStateException("Razorpay key ID, key secret, and webhook secret are required when enabled");
        }
        URI apiUri;
        try {
            apiUri = URI.create(apiBaseUrl);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("Razorpay API base URL is invalid", exception);
        }
        String host = apiUri.getHost();
        boolean loopback = "localhost".equalsIgnoreCase(host)
                || "127.0.0.1".equals(host)
                || "::1".equals(host);
        if (host == null || apiUri.getUserInfo() != null || apiUri.getQuery() != null || apiUri.getFragment() != null
                || !("https".equalsIgnoreCase(apiUri.getScheme())
                        || loopback && "http".equalsIgnoreCase(apiUri.getScheme()))) {
            throw new IllegalStateException(
                    "Razorpay API base URL must use HTTPS; HTTP is allowed only for a loopback test server");
        }
        this.keyId = keyId;
        this.keySecret = keySecret;
        this.webhookSecret = webhookSecret;
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(10));
        this.client = RestClient.builder()
                .baseUrl(apiBaseUrl)
                .requestFactory(requestFactory)
                .defaultHeaders(headers -> headers.setBasicAuth(keyId, keySecret))
                .build();
    }

    String keyId() {
        return keyId;
    }

    @Override
    public String createOrder(String receipt, long amountMinor, String currency, Map<String, String> notes) {
        try {
            RazorpayOrderResponse response = client.post()
                    .uri("/orders")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new RazorpayOrderRequest(amountMinor, currency, receipt, notes))
                    .retrieve()
                    .body(RazorpayOrderResponse.class);
            if (response == null || response.id() == null || response.id().isBlank()
                    || response.amount() != amountMinor || !currency.equals(response.currency())) {
                throw new PaymentProviderUnavailableException("Razorpay returned an invalid order response", null);
            }
            return response.id();
        } catch (RestClientException exception) {
            throw unavailable("create provider order", exception);
        }
    }

    @Override
    public ProviderPayment fetchPayment(String paymentId) {
        try {
            return toProviderPayment(client.get()
                    .uri("/payments/{paymentId}", paymentId)
                    .retrieve()
                    .body(RazorpayPaymentResponse.class));
        } catch (RestClientException exception) {
            throw unavailable("fetch provider payment", exception);
        }
    }

    @Override
    public ProviderPayment capturePayment(String paymentId, long amountMinor, String currency) {
        try {
            return toProviderPayment(client.post()
                    .uri("/payments/{paymentId}/capture", paymentId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("amount", amountMinor, "currency", currency))
                    .retrieve()
                    .body(RazorpayPaymentResponse.class));
        } catch (RestClientException exception) {
            throw unavailable("capture provider payment", exception);
        }
    }

    @Override
    public ProviderRefund refundPayment(String paymentId, long amountMinor, String currency, String idempotencyKey) {
        try {
            RazorpayRefundResponse response = client.post()
                    .uri("/payments/{paymentId}/refund", paymentId)
                    .header("X-Refund-Idempotency", idempotencyKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("amount", amountMinor, "notes", Map.of("source", "order-cancellation")))
                    .retrieve()
                    .body(RazorpayRefundResponse.class);
            if (response == null || response.id() == null || response.paymentId() == null
                    || response.status() == null || response.currency() == null) {
                throw new PaymentProviderUnavailableException("Razorpay returned an invalid refund response", null);
            }
            return new ProviderRefund(response.id(), response.paymentId(), response.amount(),
                    response.currency(), response.status());
        } catch (RestClientException exception) {
            throw unavailable("create refund", exception);
        }
    }

    @Override
    public boolean verifyCheckoutSignature(String providerOrderId, String paymentId, String signature) {
        if (providerOrderId == null || paymentId == null || signature == null
                || !signature.matches("[0-9a-fA-F]{64}")) {
            return false;
        }
        String expected = hmacHex(keySecret, providerOrderId + "|" + paymentId);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.US_ASCII), signature.toLowerCase().getBytes(StandardCharsets.US_ASCII));
    }

    @Override
    public boolean verifyWebhookSignature(byte[] rawBody, String signature) {
        if (rawBody == null || signature == null || !signature.matches("[0-9a-fA-F]{64}")) {
            return false;
        }
        String expected = hmacHex(webhookSecret, rawBody);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.US_ASCII), signature.toLowerCase().getBytes(StandardCharsets.US_ASCII));
    }

    private String hmacHex(String secret, String content) {
        return hmacHex(secret, content.getBytes(StandardCharsets.UTF_8));
    }

    private String hmacHex(String secret, byte[] content) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(content));
        } catch (Exception exception) {
            throw new IllegalStateException("HMAC-SHA256 is unavailable", exception);
        }
    }

    private ProviderPayment toProviderPayment(RazorpayPaymentResponse response) {
        if (response == null || response.id() == null || response.orderId() == null
                || response.status() == null || response.currency() == null) {
            throw new PaymentProviderUnavailableException("Razorpay returned an invalid payment response", null);
        }
        return new ProviderPayment(response.id(), response.orderId(), response.amount(), response.currency(),
                response.status(), Boolean.TRUE.equals(response.captured()));
    }

    private PaymentProviderUnavailableException unavailable(String operation, Throwable cause) {
        return new PaymentProviderUnavailableException("Razorpay could not " + operation, cause);
    }

    private record RazorpayOrderRequest(long amount, String currency, String receipt, Map<String, String> notes) {}

    private record RazorpayOrderResponse(String id, long amount, String currency) {}

    private record RazorpayPaymentResponse(
            String id,
            @JsonProperty("order_id") String orderId,
            long amount,
            String currency,
            String status,
            Boolean captured) {}

    private record RazorpayRefundResponse(
            String id,
            @JsonProperty("payment_id") String paymentId,
            long amount,
            String currency,
            String status) {}
}
