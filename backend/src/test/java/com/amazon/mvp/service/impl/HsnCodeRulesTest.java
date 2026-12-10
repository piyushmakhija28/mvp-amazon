package com.amazon.mvp.service.impl;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("HSN code rules")
class HsnCodeRulesTest {

    @Test
    @DisplayName("should accept valid 4, 6, and 8 digit HSN values")
    void shouldAcceptSupportedDigitLengths() {
        assertThat(HsnCodeRules.isValidFormat("8518")).isTrue();
        assertThat(HsnCodeRules.isValidFormat("851830")).isTrue();
        assertThat(HsnCodeRules.isValidFormat("85183000")).isTrue();
    }

    @Test
    @DisplayName("should reject blank, nonnumeric, Unicode-digit, and unsupported HSN lengths")
    void shouldRejectMalformedValues() {
        assertThat(HsnCodeRules.isValidFormat(null)).isFalse();
        assertThat(HsnCodeRules.isValidFormat(" ")).isFalse();
        assertThat(HsnCodeRules.isValidFormat("ABCD")).isFalse();
        assertThat(HsnCodeRules.isValidFormat("12345")).isFalse();
        assertThat(HsnCodeRules.isValidFormat("123456789")).isFalse();
        assertThat(HsnCodeRules.isValidFormat("٨٥١٨٣٠٠٠")).isFalse();
    }

    @Test
    @DisplayName("should apply configured seller minimum while allowing more specific product codes")
    void shouldEnforceMinimumRequiredDigits() {
        assertThat(HsnCodeRules.meetsSellerRequirement(null, 0)).isTrue();
        assertThat(HsnCodeRules.meetsSellerRequirement("8518", 0)).isTrue();
        assertThat(HsnCodeRules.meetsSellerRequirement("8518", 6)).isFalse();
        assertThat(HsnCodeRules.meetsSellerRequirement("851830", 6)).isTrue();
        assertThat(HsnCodeRules.meetsSellerRequirement("85183000", 6)).isTrue();
        assertThat(HsnCodeRules.meetsSellerRequirement(null, 6)).isFalse();
    }
}
