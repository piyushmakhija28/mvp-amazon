package com.amazon.mvp.service.impl;

import java.util.Set;

/** Shared format and seller-policy checks for Indian HSN catalog values. */
final class HsnCodeRules {

    private static final Set<Integer> VALID_DIGIT_LENGTHS = Set.of(4, 6, 8);

    private HsnCodeRules() {}

    static boolean isValidFormat(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }
        String normalized = code.trim();
        return VALID_DIGIT_LENGTHS.contains(normalized.length())
                && normalized.chars().allMatch(character -> character >= '0' && character <= '9');
    }

    static boolean meetsSellerRequirement(String code, int requiredDigits) {
        if (requiredDigits == 0) {
            return code == null || isValidFormat(code);
        }
        return isValidFormat(code) && code.trim().length() >= requiredDigits;
    }
}
