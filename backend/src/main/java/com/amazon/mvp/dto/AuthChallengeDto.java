package com.amazon.mvp.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Outbound DTO returned after credential verification, containing either a 2FA OTP challenge or direct tokens.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AuthChallengeDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private boolean requires2fa;
    private String challengeId;
    private String maskedDestination;
    private Integer expiresInSeconds;
    private String devOtpHint;
    private AuthTokenDto tokens;
}
