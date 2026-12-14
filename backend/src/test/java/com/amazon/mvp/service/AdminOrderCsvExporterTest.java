package com.amazon.mvp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.OrderSummaryDto;
import com.amazon.mvp.dto.PageMetadata;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.enums.OrderStatus;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import org.junit.jupiter.api.Test;

class AdminOrderCsvExporterTest {
    @Test
    void escapesFormulaPrefixesQuotesAndNewlines() {
        assertThat(AdminOrderCsvExporter.cell("=SUM(1,2)")).isEqualTo("\"'=SUM(1,2)\"");
        assertThat(AdminOrderCsvExporter.cell("+synthetic")).isEqualTo("\"'+synthetic\"");
        assertThat(AdminOrderCsvExporter.cell("-synthetic")).isEqualTo("\"'-synthetic\"");
        assertThat(AdminOrderCsvExporter.cell("@synthetic")).isEqualTo("\"'@synthetic\"");
        assertThat(AdminOrderCsvExporter.cell("one,\"two\"\nthree")).isEqualTo("\"one,\"\"two\"\"\nthree\"");
    }

    @Test
    void streamsAtMostFiveThousandFilteredRows() throws Exception {
        AdminServices api = mock(AdminServices.class);
        OrderSummaryDto row = OrderSummaryDto.builder().orderNumber("SYNTHETIC").build();
        PageResponseDto<OrderSummaryDto> page = PageResponseDto.<OrderSummaryDto>builder()
                .content(Collections.nCopies(100, row)).pagination(PageMetadata.builder().last(false).build()).build();
        when(api.listOrders(eq(OrderStatus.PAID), anyInt(), eq(100)))
                .thenReturn(ApiResponseDto.ok(page, "Synthetic", 200));
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        new AdminOrderCsvExporter(api, null).write(OrderStatus.PAID, null, output);
        assertThat(output.toString(StandardCharsets.UTF_8).lines()).hasSize(5001);
        verify(api, times(50)).listOrders(eq(OrderStatus.PAID), anyInt(), eq(100));
    }

    @Test
    void searchFiltersTheSameSerializedOrderDataAsTheList() throws Exception {
        AdminServices api = mock(AdminServices.class);
        OrderSummaryDto match = OrderSummaryDto.builder().orderNumber("SYN-123").customerName("Example").build();
        OrderSummaryDto other = OrderSummaryDto.builder().orderNumber("SYN-456").customerName("Sample").build();
        PageResponseDto<OrderSummaryDto> page = PageResponseDto.<OrderSummaryDto>builder()
                .content(java.util.List.of(match, other)).pagination(PageMetadata.builder().last(true).build()).build();
        when(api.listOrders(null, 0, 100)).thenReturn(ApiResponseDto.ok(page, "Synthetic", 200));
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        new AdminOrderCsvExporter(api, tools.jackson.databind.json.JsonMapper.builder().build())
                .write(null, "example", output);
        assertThat(output.toString(StandardCharsets.UTF_8)).contains("SYN-123").doesNotContain("SYN-456");
    }
}
