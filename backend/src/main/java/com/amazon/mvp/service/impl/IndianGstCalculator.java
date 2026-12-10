package com.amazon.mvp.service.impl;

import com.amazon.mvp.exception.BadRequestException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Resolves Indian place of supply and calculates a tax breakdown from the GSTIN registration state. */
@Component
class IndianGstCalculator {

    private static final Map<String, String> STATE_CODES = Map.ofEntries(
            Map.entry("jammu and kashmir", "01"), Map.entry("himachal pradesh", "02"),
            Map.entry("punjab", "03"), Map.entry("chandigarh", "04"), Map.entry("uttarakhand", "05"),
            Map.entry("haryana", "06"), Map.entry("delhi", "07"), Map.entry("rajasthan", "08"),
            Map.entry("uttar pradesh", "09"), Map.entry("bihar", "10"), Map.entry("sikkim", "11"),
            Map.entry("arunachal pradesh", "12"), Map.entry("nagaland", "13"), Map.entry("manipur", "14"),
            Map.entry("mizoram", "15"), Map.entry("tripura", "16"), Map.entry("meghalaya", "17"),
            Map.entry("assam", "18"), Map.entry("west bengal", "19"), Map.entry("jharkhand", "20"),
            Map.entry("odisha", "21"), Map.entry("orissa", "21"), Map.entry("chhattisgarh", "22"),
            Map.entry("madhya pradesh", "23"), Map.entry("gujarat", "24"),
            Map.entry("dadra and nagar haveli and daman and diu", "26"),
            Map.entry("dadra and nagar haveli", "26"), Map.entry("daman and diu", "26"),
            Map.entry("maharashtra", "27"), Map.entry("karnataka", "29"), Map.entry("goa", "30"),
            Map.entry("lakshadweep", "31"),
            Map.entry("kerala", "32"), Map.entry("tamil nadu", "33"), Map.entry("puducherry", "34"),
            Map.entry("pondicherry", "34"), Map.entry("andaman and nicobar islands", "35"),
            Map.entry("telangana", "36"), Map.entry("andhra pradesh", "37"), Map.entry("ladakh", "38"),
            Map.entry("other territory", "97"));

    private static final Map<String, String> ABBREVIATIONS = Map.ofEntries(
            Map.entry("jk", "01"), Map.entry("hp", "02"), Map.entry("ch", "04"), Map.entry("uk", "05"),
            Map.entry("hr", "06"), Map.entry("dl", "07"), Map.entry("rj", "08"), Map.entry("up", "09"),
            Map.entry("ar", "12"), Map.entry("nl", "13"), Map.entry("mn", "14"), Map.entry("mz", "15"),
            Map.entry("tr", "16"), Map.entry("ml", "17"), Map.entry("as", "18"), Map.entry("wb", "19"),
            Map.entry("jh", "20"), Map.entry("or", "21"), Map.entry("cg", "22"), Map.entry("mp", "23"),
            Map.entry("gj", "24"), Map.entry("mh", "27"), Map.entry("ka", "29"), Map.entry("ga", "30"),
            Map.entry("ld", "31"), Map.entry("kl", "32"), Map.entry("tn", "33"), Map.entry("py", "34"),
            Map.entry("an", "35"), Map.entry("ts", "36"), Map.entry("ap", "37"), Map.entry("la", "38"));

    private static final Set<String> VALID_CODES = Set.of(
            "01", "02", "03", "04", "05", "06", "07", "08", "09", "10", "11", "12", "13", "14",
            "15", "16", "17", "18", "19", "20", "21", "22", "23", "24", "26", "27", "29", "30",
            "31", "32", "33", "34", "35", "36", "37", "38", "97");

    private final String sellerStateCode;

    IndianGstCalculator(@Value("${app.invoice.gstin:29AABCA1234F1Z5}") String sellerGstin) {
        if (sellerGstin == null || sellerGstin.length() != 15 || !sellerGstin.substring(0, 2).matches("\\d{2}")) {
            throw new IllegalStateException("Seller GSTIN must start with a valid two-digit GST state code");
        }
        this.sellerStateCode = sellerGstin.substring(0, 2);
        if (!VALID_CODES.contains(sellerStateCode)) {
            throw new IllegalStateException("Seller GSTIN contains an unsupported state code");
        }
    }

    TaxBreakdown calculateLine(BigDecimal taxableAmount, BigDecimal ratePercent, String shippingState,
            String shippingCountry) {
        if (shippingCountry == null || !"india".equals(normalize(shippingCountry))) {
            throw new BadRequestException("GST checkout currently supports shipping addresses in India only");
        }
        String destinationStateCode = resolveStateCode(shippingState);
        BigDecimal rate = ratePercent != null ? ratePercent : BigDecimal.ZERO;
        BigDecimal taxAmount = taxableAmount.multiply(rate.movePointLeft(2)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal zero = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        if (sellerStateCode.equals(destinationStateCode)) {
            BigDecimal cgstAmount = taxAmount.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
            BigDecimal sgstAmount = taxAmount.subtract(cgstAmount);
            BigDecimal halfRate = rate.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
            return new TaxBreakdown(rate, halfRate, halfRate, zero, cgstAmount, sgstAmount, zero, taxAmount);
        }
        return new TaxBreakdown(rate, zero, zero, rate, zero, zero, taxAmount, taxAmount);
    }

    String resolveStateCode(String state) {
        String normalized = normalize(state);
        if (normalized.matches("\\d{2}") && VALID_CODES.contains(normalized)) {
            return normalized;
        }
        String code = STATE_CODES.get(normalized);
        if (code == null) {
            code = ABBREVIATIONS.get(normalized);
        }
        if (code == null) {
            throw new BadRequestException("shippingState must be a recognized Indian state or union territory");
        }
        return code;
    }

    private String normalize(String value) {
        if (value == null) {
            return "";
        }
        String normalized = Normalizer.normalize(value.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replace("&", " and ")
                .replaceAll("[^a-z0-9]+", " ")
                .trim();
        return normalized;
    }

    record TaxBreakdown(
            BigDecimal gstRatePercent,
            BigDecimal cgstRatePercent,
            BigDecimal sgstRatePercent,
            BigDecimal igstRatePercent,
            BigDecimal cgstAmount,
            BigDecimal sgstAmount,
            BigDecimal igstAmount,
            BigDecimal totalGstAmount) {}
}
