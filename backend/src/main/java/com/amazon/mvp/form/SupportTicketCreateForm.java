package com.amazon.mvp.form;

import com.amazon.mvp.constants.ValidationMessageConstants;
import com.amazon.mvp.enums.SupportTicketCategory;
import com.amazon.mvp.enums.SupportTicketPriority;
import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.NotBlankGroup;
import com.amazon.mvp.validation.NotNullGroup;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound request form for opening a customer support ticket.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class SupportTicketCreateForm extends ValidationMessageConstants {

    private Long orderId;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    private SupportTicketCategory category;

    private SupportTicketPriority priority;

    @NotBlank(message = FIELD_REQUIRED, groups = NotBlankGroup.class)
    @Size(max = 150, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String subject;

    @NotBlank(message = FIELD_REQUIRED, groups = NotBlankGroup.class)
    @Size(max = 2000, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String message;
}
