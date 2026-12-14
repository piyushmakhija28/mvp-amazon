package com.amazon.mvp.service;

import com.amazon.mvp.dto.OrderSummaryDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.enums.OrderStatus;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

/** Streams the same filtered order list in bounded pages. */
@Service
@RequiredArgsConstructor
public class AdminOrderCsvExporter {
    private static final int PAGE_SIZE = 100;
    private static final int MAX_ROWS = 5000;
    private final AdminServices adminServices;
    private final ObjectMapper objectMapper;

    public void write(OrderStatus status, String search, OutputStream output) throws IOException {
        Writer writer = new OutputStreamWriter(output, StandardCharsets.UTF_8);
        writer.write("Order number,Customer,Status,Items,Total,Created at,Payment method,Payment status\r\n");
        String query = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        int written = 0;
        for (int page = 0; written < MAX_ROWS; page++) {
            PageResponseDto<OrderSummaryDto> result = adminServices.listOrders(status, page, PAGE_SIZE).getData();
            for (OrderSummaryDto order : result.getContent()) {
                if (written == MAX_ROWS) break;
                if (!query.isEmpty() && !objectMapper.writeValueAsString(order).toLowerCase(Locale.ROOT).contains(query)) continue;
                writer.write(String.join(",", cell(order.getOrderNumber()), cell(order.getCustomerName()),
                        cell(order.getStatus()), cell(order.getItemCount()), cell(order.getGrandTotal()),
                        cell(order.getCreatedAt()), cell(order.getPaymentMethod()), cell(order.getPaymentStatus())));
                writer.write("\r\n");
                written++;
            }
            writer.flush();
            if (result.getContent().isEmpty() || result.getPagination().isLast()) break;
        }
    }

    static String cell(Object value) {
        String text = value == null ? "" : value.toString();
        if (!text.isEmpty() && "=+-@".indexOf(text.charAt(0)) >= 0) text = "'" + text;
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }
}
