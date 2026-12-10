package com.amazon.mvp.repository;

import java.util.List;
import java.util.Optional;
import com.amazon.mvp.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for Category entities.
 */
public interface CategoryRepository extends JpaRepository<Category, Long> {

    /**
     * Finds a category by its URL-friendly slug, ignoring case.
     *
     * @param slug category slug
     * @return optional matching category
     */
    Optional<Category> findBySlugIgnoreCase(String slug);

    /**
     * Lists all categories ordered alphabetically by name.
     *
     * @return ordered list of categories
     */
    List<Category> findAllByOrderByNameAsc();
}
