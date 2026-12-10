package com.amazon.mvp.dto;

import com.amazon.mvp.enums.Role;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Outbound DTO representing a user's full profile.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UserDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String fullName;
    private String email;
    private String phone;
    private Role role;
    private boolean twoFactorEnabled;
    private boolean enabled;
    private LocalDateTime dpdpConsentAt;
    private LocalDateTime createdAt;
}
