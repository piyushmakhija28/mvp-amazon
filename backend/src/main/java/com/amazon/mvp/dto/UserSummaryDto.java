package com.amazon.mvp.dto;

import com.amazon.mvp.enums.Role;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Outbound summary DTO representing a user in administrative listings.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UserSummaryDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String fullName;
    private String email;
    private Role role;
    private boolean enabled;
}
