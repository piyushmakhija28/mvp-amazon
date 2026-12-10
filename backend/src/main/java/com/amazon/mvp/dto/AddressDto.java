package com.amazon.mvp.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Outbound DTO representing a saved customer shipping address.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AddressDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String fullName;
    private String phone;
    private String line1;
    private String line2;
    private String landmark;
    private String city;
    private String state;
    private String postalCode;
    private String country;

    @JsonProperty("isDefault")
    private boolean isDefault;
}
