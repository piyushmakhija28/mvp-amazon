package com.amazon.mvp.form;

import com.amazon.mvp.enums.Role;
import com.amazon.mvp.validation.NotNullGroup;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Validated inbound form for updating a user's role or active status by an administrator.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class UserRoleUpdateForm {

    @NotNull(message = "Role is required", groups = NotNullGroup.class)
    private Role role;

    private Boolean enabled;
}
