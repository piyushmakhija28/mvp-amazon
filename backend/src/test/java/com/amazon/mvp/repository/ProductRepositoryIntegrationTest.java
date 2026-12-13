package com.amazon.mvp.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.amazon.mvp.entity.Category;
import com.amazon.mvp.entity.Product;
import java.math.BigDecimal;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * JPA slice integration tests for {@link ProductRepository} against the dev H2/Flyway schema.
 */
@DataJpaTest
@ActiveProfiles("test")
@DisplayName("ProductRepository Integration Tests")
class ProductRepositoryIntegrationTest {

    @Test
    void relatedProductsFilterAndRankByRatingThenReviewCount() {
        Category category = categoryRepository.save(Category.builder()
                .name("Synthetic category").slug("synthetic-related").description("Synthetic").build());
        Category other = categoryRepository.save(Category.builder()
                .name("Other category").slug("synthetic-other").description("Synthetic").build());
        Product source = relatedFixture(category, "REL-SOURCE", 5.0, 99, true);
        Product lower = relatedFixture(category, "REL-LOWER", 4.0, 20, true);
        Product fewer = relatedFixture(category, "REL-FEWER", 4.5, 2, true);
        Product more = relatedFixture(category, "REL-MORE", 4.5, 5, true);
        relatedFixture(category, "REL-INACTIVE", 5.0, 99, false);
        relatedFixture(other, "REL-OTHER", 5.0, 99, true);
        assertThat(productRepository.findRelated(category.getId(), source.getId(),
                org.springframework.data.domain.PageRequest.of(0, 3)))
                .extracting(Product::getId).containsExactly(more.getId(), fewer.getId(), lower.getId());
    }

    private Product relatedFixture(Category category, String sku, double rating, int reviews, boolean active) {
        return productRepository.save(Product.builder().sku(sku).title("Synthetic item").description("Synthetic")
                .price(BigDecimal.ONE).mrp(BigDecimal.ONE).stockQuantity(1).category(category)
                .averageRating(rating).reviewCount(reviews).active(active).build());
    }

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private EntityManager entityManager;

    /**
     * Verifies SKU existence check returns true case-insensitively for a persisted product.
     */
    @Test
    @DisplayName("should detect existing SKU case-insensitively")
    void shouldDetectExistingSkuCaseInsensitively() {
        Category category = categoryRepository.save(Category.builder()
                .name("Test Gadgets")
                .slug("test-gadgets")
                .description("Test category")
                .build());

        productRepository.save(Product.builder()
                .sku("TEST-SKU-101")
                .title("Test Wireless Mouse")
                .brand("TestBrand")
                .description("Ergonomic wireless mouse")
                .price(new BigDecimal("999.00"))
                .mrp(new BigDecimal("1499.00"))
                .stockQuantity(25)
                .category(category)
                .primeEligible(true)
                .active(true)
                .build());

        assertThat(productRepository.existsBySkuIgnoreCase("test-sku-101")).isTrue();
        assertThat(productRepository.existsBySkuIgnoreCase("NON-EXISTENT-SKU")).isFalse();
    }

    /**
     * Verifies active product counts by category and low-stock threshold queries.
     */
    @Test
    @DisplayName("should count active products by category and low-stock threshold")
    void shouldCountActiveProductsByCategoryAndLowStock() {
        Category category = categoryRepository.save(Category.builder()
                .name("Test Audio")
                .slug("test-audio")
                .description("Audio equipment")
                .build());

        productRepository.save(Product.builder()
                .sku("AUDIO-001")
                .title("Studio Headphones")
                .brand("SoundMax")
                .description("Over-ear headphones")
                .price(new BigDecimal("2999.00"))
                .mrp(new BigDecimal("3999.00"))
                .stockQuantity(5)
                .category(category)
                .active(true)
                .build());

        productRepository.save(Product.builder()
                .sku("AUDIO-002")
                .title("Archived Speaker")
                .brand("SoundMax")
                .description("Discontinued speaker")
                .price(new BigDecimal("1999.00"))
                .mrp(new BigDecimal("2499.00"))
                .stockQuantity(2)
                .category(category)
                .active(false)
                .build());

        long activeInCategory = productRepository.countByCategoryIdAndActiveTrue(category.getId());
        long lowStockCount = productRepository.countActiveProductsWithAvailableStockAtMost(10);

        assertThat(activeInCategory).isEqualTo(1L);
        assertThat(lowStockCount).isGreaterThanOrEqualTo(1L);
    }

    @Test
    @DisplayName("should version inventory reservation, consumption, and release updates")
    void shouldAdvanceVersionForInventoryBulkUpdates() {
        Product product = activeProduct("ELC-1001");
        int originalStock = product.getStockQuantity();
        int originalReserved = product.getReservedQuantity();
        long originalVersion = product.getVersion();

        assertThat(productRepository.reserveStockIfAvailable(product.getId(), 1)).isEqualTo(1);
        entityManager.clear();
        Product afterReservation = productRepository.findById(product.getId()).orElseThrow();
        assertThat(afterReservation.getStockQuantity()).isEqualTo(originalStock);
        assertThat(afterReservation.getReservedQuantity()).isEqualTo(originalReserved + 1);
        assertThat(afterReservation.getAvailableStockQuantity()).isEqualTo(originalStock - originalReserved - 1);
        assertThat(afterReservation.getVersion()).isEqualTo(originalVersion + 1);

        assertThat(productRepository.consumeReservedStock(product.getId(), 1)).isEqualTo(1);
        entityManager.clear();
        Product afterConsumption = productRepository.findById(product.getId()).orElseThrow();
        assertThat(afterConsumption.getStockQuantity()).isEqualTo(originalStock - 1);
        assertThat(afterConsumption.getReservedQuantity()).isEqualTo(originalReserved);
        assertThat(afterConsumption.getVersion()).isEqualTo(originalVersion + 2);

        assertThat(productRepository.reserveStockIfAvailable(product.getId(), 1)).isEqualTo(1);
        assertThat(productRepository.releaseReservedStock(product.getId(), 1)).isEqualTo(1);
        entityManager.clear();
        Product afterRelease = productRepository.findById(product.getId()).orElseThrow();
        assertThat(afterRelease.getStockQuantity()).isEqualTo(originalStock - 1);
        assertThat(afterRelease.getReservedQuantity()).isEqualTo(originalReserved);
        assertThat(afterRelease.getVersion()).isEqualTo(originalVersion + 4);
    }

    @Test
    @DisplayName("should reject a stale catalog edit after inventory changed concurrently")
    void shouldRejectStaleProductEditAfterInventoryMutation() {
        Product staleAdminEdit = activeProduct("ELC-1001");
        assertThat(productRepository.reserveStockIfAvailable(staleAdminEdit.getId(), 1)).isEqualTo(1);
        staleAdminEdit.setTitle("Stale admin title");

        assertThatThrownBy(productRepository::flush)
                .isInstanceOf(org.springframework.orm.ObjectOptimisticLockingFailureException.class);
    }

    private Product activeProduct(String sku) {
        Product product = productRepository.findBySkuIgnoreCase(sku).orElseThrow();
        if (!product.isActive()) {
            product.setActive(true);
            productRepository.saveAndFlush(product);
        }
        return product;
    }
}
