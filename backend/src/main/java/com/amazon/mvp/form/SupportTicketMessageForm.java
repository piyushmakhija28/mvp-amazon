package com.amazon.mvp.form;

import com.amazon.mvp.constants.ValidationMessageConstants;
import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.NotBlankGroup;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound request form for posting a reply to a support ticket thread.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class SupportTicketMessageForm extends ValidationMessageConstants {

    @NotBlank(message = FIELD_REQUIRED, groups = NotBlankGroup.class)
    @Size(max = 2000, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String message;
}
