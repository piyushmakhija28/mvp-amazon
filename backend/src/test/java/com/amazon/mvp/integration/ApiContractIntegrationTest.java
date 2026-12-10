package com.amazon.mvp.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Arrays;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import com.amazon.mvp.enums.OrderStatus;
import com.amazon.mvp.enums.PaymentMethod;
import com.amazon.mvp.enums.PaymentStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.yaml.snakeyaml.Yaml;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Guards parity between controller routes, runtime generated OpenAPI, and the maintained YAML contract.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("API Contract Integration Tests")
class ApiContractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @Test
    @DisplayName("should document every versioned API route in generated and maintained OpenAPI contracts")
    void shouldKeepControllerAndOpenApiRoutesInSync() throws Exception {
        Map<String, Set<String>> controllerOperations = new HashMap<>();
        handlerMapping.getHandlerMethods().forEach((mapping, handler) -> {
            Set<String> methods = mapping.getMethodsCondition().getMethods().stream()
                    .map(method -> method.name().toLowerCase())
                    .collect(Collectors.toSet());
            mapping.getPatternValues().stream()
                    .filter(path -> path.startsWith("/api/v1/"))
                    .forEach(path -> controllerOperations
                            .computeIfAbsent(path, ignored -> new HashSet<>())
                            .addAll(methods));
        });

        MvcResult generatedResult = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode generatedDocument = objectMapper.readTree(generatedResult.getResponse().getContentAsString());
        Map<String, Set<String>> generatedOperations = new HashMap<>();
        generatedDocument.path("paths").propertyNames().forEach(path -> {
            Set<String> methods = new HashSet<>();
            generatedDocument.path("paths").path(path).propertyNames().stream()
                    .filter(method -> List.of("get", "post", "put", "patch", "delete", "head", "options", "trace")
                            .contains(method))
                    .forEach(methods::add);
            if (path.startsWith("/api/v1/")) {
                generatedOperations.put(path, methods);
            }
        });

        Map<?, ?> maintainedDocument;
        try (InputStream contract = Files.newInputStream(Path.of("..", "docs", "api", "openapi.yaml"))) {
            maintainedDocument = new Yaml().load(contract);
        }
        Map<?, ?> maintainedPaths = (Map<?, ?>) maintainedDocument.get("paths");

        assertThat(controllerOperations).isNotEmpty();
        assertThat(generatedOperations).isEqualTo(controllerOperations);
        Map<String, Set<String>> maintainedOperations = new HashMap<>();
        maintainedPaths.forEach((path, pathItem) -> {
            if (path.toString().startsWith("/api/v1/")) {
                Map<?, ?> operations = (Map<?, ?>) pathItem;
                Set<String> methods = operations.keySet().stream()
                        .map(Object::toString)
                        .filter(method -> List.of("get", "post", "put", "patch", "delete", "head", "options", "trace")
                                .contains(method))
                        .collect(Collectors.toSet());
                maintainedOperations.put(path.toString(), methods);
            }
        });
        assertThat(maintainedOperations).isEqualTo(controllerOperations);
    }

    @Test
    @DisplayName("should keep maintained payment and order enum schemas aligned with backend enums")
    void shouldKeepEnumSchemasAlignedWithBackend() throws Exception {
        Map<?, ?> schemas = loadMaintainedSchemas();

        assertEnumSchema(schemas, "OrderStatus", Arrays.stream(OrderStatus.values()).map(Enum::name).toList());
        assertEnumSchema(schemas, "PaymentMethod", Arrays.stream(PaymentMethod.values()).map(Enum::name).toList());
        assertEnumSchema(schemas, "PaymentStatus", Arrays.stream(PaymentStatus.values()).map(Enum::name).toList());
    }

    @Test
    @DisplayName("should document critical order, password, and pricing validation boundaries")
    void shouldDocumentCriticalValidationBoundaries() throws Exception {
        Map<?, ?> schemas = loadMaintainedSchemas();
        Map<?, ?> orderCreate = (Map<?, ?>) schemas.get("OrderCreateForm");
        assertThat(orderCreate.get("required")).isEqualTo(List.of("items"));
        List<?> addressAlternatives = (List<?>) orderCreate.get("anyOf");
        assertThat(addressAlternatives).hasSize(2);
        assertThat(((Map<?, ?>) addressAlternatives.get(0)).get("required"))
                .isEqualTo(List.of("addressId"));
        assertThat(((Map<?, ?>) addressAlternatives.get(1)).get("required"))
                .isEqualTo(List.of("shippingFullName", "shippingPhone", "shippingLine1", "shippingCity",
                        "shippingState", "shippingPostalCode", "shippingCountry"));
        Map<?, ?> orderProperties = (Map<?, ?>) orderCreate.get("properties");
        assertThat(((Map<?, ?>) orderProperties.get("shippingPhone")).get("pattern"))
                .isEqualTo("^\\+?[0-9]{7,15}$");
        Map<?, ?> inlinePostalCode = (Map<?, ?>) orderProperties.get("shippingPostalCode");
        assertThat(inlinePostalCode.get("minLength")).isEqualTo(6);
        assertThat(inlinePostalCode.get("maxLength")).isEqualTo(6);
        assertThat(inlinePostalCode.get("pattern")).isEqualTo("^[1-9][0-9]{5}$");
        Map<?, ?> items = (Map<?, ?>) orderProperties.get("items");
        assertThat(items.get("minItems")).isEqualTo(1);
        assertThat(items.get("maxItems")).isEqualTo(100);
        Map<?, ?> itemSchema = (Map<?, ?>) items.get("items");
        Map<?, ?> itemProperties = (Map<?, ?>) itemSchema.get("properties");
        assertThat(((Map<?, ?>) itemProperties.get("productId")).get("minimum")).isEqualTo(1);
        assertThat(((Map<?, ?>) itemProperties.get("quantity")).get("minimum")).isEqualTo(1);
        assertThat(((Map<?, ?>) itemProperties.get("quantity")).get("maximum")).isEqualTo(20);

        Map<?, ?> signUp = (Map<?, ?>) schemas.get("SignUpForm");
        assertThat(((Map<?, ?>) ((Map<?, ?>) signUp.get("properties")).get("password")).get("maxLength"))
                .isEqualTo(72);
        Map<?, ?> productCreate = (Map<?, ?>) schemas.get("ProductCreateForm");
        assertThat(((Map<?, ?>) ((Map<?, ?>) productCreate.get("properties")).get("gstRatePercent")).get("maximum"))
                .isEqualTo(100);

        for (String addressSchemaName : List.of("AddressCreateForm", "AddressUpdateForm")) {
            Map<?, ?> addressSchema = (Map<?, ?>) schemas.get(addressSchemaName);
            Map<?, ?> postalCode = property(addressSchema, "postalCode");
            assertThat(postalCode.get("minLength")).isEqualTo(6);
            assertThat(postalCode.get("maxLength")).isEqualTo(6);
            assertThat(postalCode.get("pattern")).isEqualTo("^[1-9][0-9]{5}$");
        }

        JsonNode generatedSchemas = objectMapper.readTree(mockMvc.perform(get("/v3/api-docs"))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString())
                .path("components").path("schemas");
        for (String addressSchemaName : List.of("AddressCreateForm", "AddressUpdateForm")) {
            JsonNode generatedPostalCode = generatedSchemas.path(addressSchemaName)
                    .path("properties").path("postalCode");
            assertThat(generatedPostalCode.path("minLength").asInt()).isEqualTo(6);
            assertThat(generatedPostalCode.path("maxLength").asInt()).isEqualTo(6);
            assertThat(generatedPostalCode.path("pattern").asText()).isEqualTo("^[1-9][0-9]{5}$");
        }
        JsonNode generatedCheckoutPin = generatedSchemas.path("OrderCreateForm")
                .path("properties").path("shippingPostalCode");
        assertThat(generatedCheckoutPin.path("minLength").asInt()).isEqualTo(6);
        assertThat(generatedCheckoutPin.path("maxLength").asInt()).isEqualTo(6);
        assertThat(generatedCheckoutPin.path("pattern").asText()).isEqualTo("^[1-9][0-9]{5}$");
    }

    @Test
    @DisplayName("should document product, review, catalog query, and payment validation boundaries")
    void shouldDocumentProductReviewCatalogAndPaymentBoundaries() throws Exception {
        Map<?, ?> schemas = loadMaintainedSchemas();

        Map<?, ?> productUpdate = (Map<?, ?>) schemas.get("ProductUpdateForm");
        assertThat(productUpdate.get("minProperties")).isEqualTo(1);
        assertThat(property(productUpdate, "title").get("pattern")).isEqualTo("^.*\\S.*$");
        assertThat(property(productUpdate, "description").get("pattern")).isEqualTo("^.*\\S.*$");
        Map<?, ?> gallery = property(productUpdate, "galleryUrls");
        assertThat(gallery.get("maxItems")).isEqualTo(20);
        Map<?, ?> galleryItem = (Map<?, ?>) gallery.get("items");
        assertThat(galleryItem.get("minLength")).isEqualTo(1);
        assertThat(galleryItem.get("maxLength")).isEqualTo(500);
        assertThat(galleryItem.get("pattern")).isEqualTo("^.*\\S.*$");

        Map<?, ?> reviewUpdate = (Map<?, ?>) schemas.get("ReviewUpdateForm");
        assertThat(reviewUpdate.get("minProperties")).isEqualTo(1);
        assertThat(reviewUpdate.get("description").toString())
                .contains("At least one field", "must not be blank");
        Map<?, ?> reviewRating = property(reviewUpdate, "rating");
        assertThat(reviewRating.get("minimum")).isEqualTo(1);
        assertThat(reviewRating.get("maximum")).isEqualTo(5);
        Map<?, ?> reviewTitle = property(reviewUpdate, "title");
        assertThat(reviewTitle.get("minLength")).isEqualTo(1);
        assertThat(reviewTitle.get("maxLength")).isEqualTo(150);
        assertThat(property(reviewUpdate, "comment").get("maxLength")).isEqualTo(2000);

        Map<?, ?> maintainedPaths = (Map<?, ?>) loadMaintainedDocument().get("paths");
        Map<?, ?> catalogGet = (Map<?, ?>) ((Map<?, ?>) maintainedPaths.get("/api/v1/products")).get("get");
        assertThat(queryParameter(catalogGet, "size").get("maximum")).isEqualTo(100);
        for (String path : List.of("/api/v1/products/{productId}/reviews", "/api/v1/orders",
                "/api/v1/admin/orders", "/api/v1/admin/users", "/api/v1/admin/products")) {
            Map<?, ?> operation = (Map<?, ?>) ((Map<?, ?>) maintainedPaths.get(path)).get("get");
            assertThat(queryParameter(operation, "size").get("maximum"))
                    .as("maximum page size documented for %s", path)
                    .isEqualTo(100);
        }
        assertThat(queryParameter(catalogGet, "q").get("maxLength")).isEqualTo(200);
        assertThat(queryParameter(catalogGet, "categoryId").get("minimum")).isEqualTo(1);
        assertThat(queryParameter(catalogGet, "minPrice").get("minimum")).isEqualTo(0);
        assertThat(queryParameter(catalogGet, "maxPrice").get("minimum")).isEqualTo(0);
        assertThat(queryParameter(catalogGet, "minRating").get("minimum")).isEqualTo(0);
        assertThat(queryParameter(catalogGet, "minRating").get("maximum")).isEqualTo(5);
        assertThat(queryParameter(catalogGet, "minDiscountPercent").get("minimum")).isEqualTo(0);
        assertThat(queryParameter(catalogGet, "minDiscountPercent").get("maximum")).isEqualTo(100);
        assertThat(queryParameter(catalogGet, "brand").get("maxLength")).isEqualTo(100);
        Map<?, ?> suggestGet = (Map<?, ?>) ((Map<?, ?>) maintainedPaths.get("/api/v1/products/suggest")).get("get");
        assertThat(queryParameter(suggestGet, "q").get("maxLength")).isEqualTo(200);

        Map<?, ?> profileUpdate = (Map<?, ?>) schemas.get("UserProfileUpdateForm");
        assertThat(property(profileUpdate, "fullName").get("minLength")).isEqualTo(2);
        assertThat(property(profileUpdate, "fullName").get("maxLength")).isEqualTo(100);
        assertThat(property(profileUpdate, "fullName").get("pattern")).isEqualTo("^(?=.*\\S).+$");
        assertThat(property(profileUpdate, "currentPassword").get("maxLength")).isEqualTo(72);

        Map<?, ?> cartUpdate = (Map<?, ?>) schemas.get("CartItemUpdateForm");
        assertThat(property(cartUpdate, "quantity").get("minimum")).isEqualTo(1);
        assertThat(property(cartUpdate, "quantity").get("maximum")).isEqualTo(20);

        Map<?, ?> paymentInitiate = (Map<?, ?>) schemas.get("PaymentInitiateForm");
        assertThat(paymentInitiate.get("required"))
                .isEqualTo(List.of("orderId", "paymentMethod", "idempotencyKey"));
        assertThat(property(paymentInitiate, "idempotencyKey").get("minLength")).isEqualTo(1);
        assertThat(property(paymentInitiate, "idempotencyKey").get("maxLength")).isEqualTo(100);
        assertThat(property(paymentInitiate, "orderId").get("minimum")).isEqualTo(1);
        assertThat(property(paymentInitiate, "cardLast4").get("pattern")).isEqualTo("^[0-9]{4}$");
        assertThat(property(paymentInitiate, "cardNetwork").get("pattern"))
                .isEqualTo("^[A-Za-z0-9 -]{1,30}$");
        assertThat(property(paymentInitiate, "upiId").get("pattern"))
                .isEqualTo("^[A-Za-z0-9._-]{2,50}@[A-Za-z0-9.-]{2,50}$");
        assertThat(property(paymentInitiate, "bankCode").get("pattern"))
                .isEqualTo("^[A-Za-z0-9_-]{2,30}$");
        assertThat(paymentInitiate.get("description").toString())
                .contains("Only one active payment challenge", "changed details");
        Map<?, ?> addressUpdate = (Map<?, ?>) schemas.get("AddressUpdateForm");
        assertThat(addressUpdate.get("minProperties")).isEqualTo(1);
        assertThat(property(addressUpdate, "phone").get("pattern")).isEqualTo("^\\+?[0-9]{7,15}$");
        assertThat(property(addressUpdate, "line1").get("pattern")).isEqualTo("^.*\\S.*$");
        Map<?, ?> paymentConfirm = (Map<?, ?>) schemas.get("PaymentConfirmForm");
        assertThat(paymentConfirm.get("required")).isEqualTo(List.of("transactionId"));
        assertThat(property(paymentConfirm, "transactionId").get("minLength")).isEqualTo(1);
        assertThat(property(paymentConfirm, "transactionId").get("maxLength")).isEqualTo(64);
        assertThat(property(paymentConfirm, "otpCode").get("pattern")).isEqualTo("^[0-9]{6}$");
    }

    @Test
    @DisplayName("should align HSN validation and invoice snapshot fields in generated and maintained OpenAPI")
    void shouldDocumentHsnAndInvoiceSnapshotContracts() throws Exception {
        Map<?, ?> schemas = loadMaintainedSchemas();
        for (String schemaName : List.of("ProductCreateForm", "ProductUpdateForm")) {
            Map<?, ?> schema = (Map<?, ?>) schemas.get(schemaName);
            Object required = schema.get("required");
            assertThat(required == null || !((List<?>) required).contains("hsnCode")).isTrue();
            Map<?, ?> hsn = property(schema, "hsnCode");
            assertThat(hsn.get("maxLength")).isEqualTo(8);
            assertThat(hsn.get("pattern")).isEqualTo("^(?:|[0-9]{4}|[0-9]{6}|[0-9]{8})$");
        }

        Map<?, ?> invoice = (Map<?, ?>) schemas.get("InvoiceDto");
        Map<?, ?> invoiceProperties = (Map<?, ?>) invoice.get("properties");
        assertThat(invoiceProperties.keySet().containsAll(List.of("sellerName", "sellerAddress", "buyerName", "buyerPhone",
                "shippingAddress", "placeOfSupply", "igstAmount", "shippingFee", "items"))).isTrue();
        Map<?, ?> itemProperties = (Map<?, ?>) ((Map<?, ?>) schemas.get("OrderItemDto")).get("properties");
        assertThat(itemProperties.keySet().containsAll(List.of("taxableAmount", "gstRatePercent", "hsnCode", "cgstRatePercent",
                "sgstRatePercent", "igstRatePercent", "cgstAmount", "sgstAmount", "igstAmount"))).isTrue();

        MvcResult result = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk()).andReturn();
        JsonNode generatedSchemas = objectMapper.readTree(result.getResponse().getContentAsString())
                .path("components").path("schemas");
        assertThat(generatedSchemas.path("ProductCreateForm").path("properties").path("hsnCode")
                .path("pattern").asText()).isEqualTo("^(?:|[0-9]{4}|[0-9]{6}|[0-9]{8})$");
        assertThat(generatedSchemas.path("InvoiceDto").path("properties").has("placeOfSupply")).isTrue();
        assertThat(generatedSchemas.path("InvoiceDto").path("properties").has("items")).isTrue();
    }

    @Test
    @DisplayName("should document admin low-stock product details and payment-safe order transitions")
    void shouldDocumentAdminDashboardLowStockListAndOrderTransitions() throws Exception {
        Map<?, ?> schemas = loadMaintainedSchemas();
        Map<?, ?> dashboard = (Map<?, ?>) schemas.get("AdminDashboardDto");
        Map<?, ?> lowStockList = property(dashboard, "lowStockProductList");
        assertThat(lowStockList.get("type")).isEqualTo("array");
        assertThat(lowStockList.get("maxItems")).isEqualTo(10);
        assertThat(((Map<?, ?>) lowStockList.get("items")).get("$ref"))
                .isEqualTo("#/components/schemas/ProductSummaryDto");

        Map<?, ?> paths = (Map<?, ?>) loadMaintainedDocument().get("paths");
        Map<?, ?> statusPatch = (Map<?, ?>) ((Map<?, ?>) paths.get("/api/v1/admin/orders/{orderId}/status"))
                .get("patch");
        assertThat(statusPatch.get("description").toString())
                .contains("PAYMENT_PENDING to CANCELLED", "Successful payment processing", "not this admin endpoint")
                .doesNotContain("PAYMENT_PENDING to PAID, CONFIRMED");

        JsonNode generatedDashboardList = objectMapper.readTree(mockMvc.perform(get("/v3/api-docs"))
                        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
                .path("components").path("schemas").path("AdminDashboardDto")
                .path("properties").path("lowStockProductList");
        assertThat(generatedDashboardList.path("maxItems").asInt()).isEqualTo(10);
    }

    private void assertEnumSchema(Map<?, ?> schemas, String schemaName, List<String> expectedValues) {
        Map<?, ?> schema = (Map<?, ?>) schemas.get(schemaName);
        assertThat(schema.get("enum")).isEqualTo(expectedValues);
    }

    private Map<?, ?> loadMaintainedSchemas() throws Exception {
        Map<?, ?> maintainedDocument = loadMaintainedDocument();
        return (Map<?, ?>) ((Map<?, ?>) maintainedDocument.get("components")).get("schemas");
    }

    private Map<?, ?> loadMaintainedDocument() throws Exception {
        Map<?, ?> maintainedDocument;
        try (InputStream contract = Files.newInputStream(Path.of("..", "docs", "api", "openapi.yaml"))) {
            maintainedDocument = new Yaml().load(contract);
        }
        return maintainedDocument;
    }

    private Map<?, ?> property(Map<?, ?> schema, String propertyName) {
        return (Map<?, ?>) ((Map<?, ?>) schema.get("properties")).get(propertyName);
    }

    private Map<?, ?> queryParameter(Map<?, ?> operation, String parameterName) {
        List<?> parameters = (List<?>) operation.get("parameters");
        return parameters.stream()
                .map(Map.class::cast)
                .filter(parameter -> parameterName.equals(parameter.get("name")))
                .map(parameter -> (Map<?, ?>) parameter.get("schema"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing query parameter schema: " + parameterName));
    }
}
