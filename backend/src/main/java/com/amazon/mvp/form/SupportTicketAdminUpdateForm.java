package com.amazon.mvp.form;

import com.amazon.mvp.constants.ValidationMessageConstants;
import com.amazon.mvp.enums.SupportTicketPriority;
import com.amazon.mvp.enums.SupportTicketStatus;
import com.amazon.mvp.validation.LengthGroup;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound administrative request form for updating a support ticket's status, priority, or resolution note.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class SupportTicketAdminUpdateForm extends ValidationMessageConstants {

    private SupportTicketStatus status;

    private SupportTicketPriority priority;

    @Size(max = 500, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String resolutionNote;
}
