package com.amazon.mvp.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.Page;

/**
 * Generic paginated response payload containing content items and pagination metadata.
 *
 * @param <T> element DTO type
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PageResponseDto<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<T> content;
    private PageMetadata pagination;

    /**
     * Converts a Spring Data Page of mapped DTOs into a PageResponseDto.
     *
     * @param page Spring Data page
     * @param <T>  element DTO type
     * @return paginated response DTO
     */
    public static <T> PageResponseDto<T> from(Page<T> page) {
        return PageResponseDto.<T>builder()
                .content(page.getContent())
                .pagination(PageMetadata.from(page))
                .build();
    }
}
