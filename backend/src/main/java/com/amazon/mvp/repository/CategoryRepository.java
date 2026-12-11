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

    /**
     * Lists all categories ordered by display order then name.
     *
     * @return ordered list of all categories
     */
    List<Category> findAllByOrderByDisplayOrderAscNameAsc();

    /**
     * Lists active storefront categories ordered by display order then name.
     *
     * @return ordered list of active categories
     */
    List<Category> findByActiveTrueOrderByDisplayOrderAscNameAsc();

    /**
     * Checks whether a category with the given name already exists.
     *
     * @param name category display name
     * @return true if a matching category exists
     */
    boolean existsByNameIgnoreCase(String name);

    /**
     * Checks whether a category with the given slug already exists.
     *
     * @param slug category URL slug
     * @return true if a matching category exists
     */
    boolean existsBySlugIgnoreCase(String slug);
}
