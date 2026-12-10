package com.amazon.mvp.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.amazon.mvp.exception.BadRequestException;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Indian GST calculator")
class IndianGstCalculatorTest {

    private final IndianGstCalculator calculator = new IndianGstCalculator("29AABCA1234F1Z5");

    @Test
    @DisplayName("splits intra-state GST into equal CGST and SGST rates and amounts")
    void splitsIntraStateTax() {
        var tax = calculator.calculateLine(new BigDecimal("1000.00"), new BigDecimal("18.00"), "KA", "India");

        assertThat(tax.cgstRatePercent()).isEqualByComparingTo("9.00");
        assertThat(tax.sgstRatePercent()).isEqualByComparingTo("9.00");
        assertThat(tax.igstRatePercent()).isEqualByComparingTo("0.00");
        assertThat(tax.cgstAmount()).isEqualByComparingTo("90.00");
        assertThat(tax.sgstAmount()).isEqualByComparingTo("90.00");
        assertThat(tax.igstAmount()).isEqualByComparingTo("0.00");
        assertThat(tax.totalGstAmount()).isEqualByComparingTo("180.00");
    }

    @Test
    @DisplayName("uses full configured rate as IGST for inter-state supply")
    void calculatesInterStateIgst() {
        var tax = calculator.calculateLine(new BigDecimal("1000.00"), new BigDecimal("5.00"), "West Bengal", "India");

        assertThat(tax.cgstAmount()).isEqualByComparingTo("0.00");
        assertThat(tax.sgstAmount()).isEqualByComparingTo("0.00");
        assertThat(tax.igstRatePercent()).isEqualByComparingTo("5.00");
        assertThat(tax.igstAmount()).isEqualByComparingTo("50.00");
        assertThat(tax.totalGstAmount()).isEqualByComparingTo("50.00");
    }

    @Test
    @DisplayName("rounds a half-paisa GST result once to currency precision")
    void roundsTaxToPaisa() {
        var tax = calculator.calculateLine(new BigDecimal("1.00"), new BigDecimal("5.00"), "West Bengal", "India");

        assertThat(tax.igstAmount()).isEqualByComparingTo("0.05");
    }

    @Test
    @DisplayName("keeps zero-rated lines at zero while resolving place of supply")
    void handlesZeroRate() {
        var tax = calculator.calculateLine(new BigDecimal("99.99"), BigDecimal.ZERO, "Karnataka", "India");

        assertThat(tax.totalGstAmount()).isEqualByComparingTo("0.00");
        assertThat(tax.cgstRatePercent()).isEqualByComparingTo("0.00");
        assertThat(tax.sgstRatePercent()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("rejects an unrecognized place-of-supply state")
    void rejectsUnknownState() {
        assertThatThrownBy(() -> calculator.calculateLine(BigDecimal.TEN, new BigDecimal("18.00"), "Unknown", "India"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("recognized Indian state");
    }

    @Test
    @DisplayName("rejects a destination country without configured GST treatment")
    void rejectsUnsupportedCountry() {
        assertThatThrownBy(() -> calculator.calculateLine(BigDecimal.TEN, new BigDecimal("18.00"), "Karnataka", "USA"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("supports shipping addresses in India only");
    }

    @Test
    @DisplayName("fails configuration when seller GSTIN has no supported state prefix")
    void rejectsUnsupportedSellerGstinPrefix() {
        assertThatThrownBy(() -> new IndianGstCalculator("00AABCA1234F1Z5"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("unsupported state code");
    }
}
