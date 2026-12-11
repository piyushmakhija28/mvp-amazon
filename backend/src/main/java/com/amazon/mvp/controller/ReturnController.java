package com.amazon.mvp.controller;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.dto.ReturnRequestDto;
import com.amazon.mvp.service.ReturnService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing customer return and exchange request retrieval and cancellation endpoints.
 */
@RestController
@RequestMapping("/api/v1/returns")
@RequiredArgsConstructor
@Tag(name = "Returns", description = "Customer return and exchange request lifecycle")
public class ReturnController {

    private final ReturnService returnService;

    /**
     * Lists paginated return requests owned by the authenticated customer.
     *
     * @param page zero-based page index
     * @param size page size
     * @return wrapped PageResponseDto of ReturnRequestDto
     */
    @GetMapping
    @Operation(summary = "List customer return requests")
    public ResponseEntity<ApiResponseDto<PageResponseDto<ReturnRequestDto>>> listMyReturns(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        ApiResponseDto<PageResponseDto<ReturnRequestDto>> response = returnService.listMyReturns(page, size);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Retrieves details for a single return request owned by the customer or any return for an admin.
     *
     * @param returnId return request identifier
     * @return wrapped ReturnRequestDto
     */
    @GetMapping("/{returnId}")
    @Operation(summary = "Get return request details")
    public ResponseEntity<ApiResponseDto<ReturnRequestDto>> getReturnById(@PathVariable Long returnId) {
        ApiResponseDto<ReturnRequestDto> response = returnService.getReturnById(returnId);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Cancels a pending customer return request before administrative approval.
     *
     * @param returnId return request identifier
     * @return wrapped updated ReturnRequestDto
     */
    @PostMapping("/{returnId}/cancel")
    @Operation(summary = "Cancel a pending return request")
    public ResponseEntity<ApiResponseDto<ReturnRequestDto>> cancelReturn(@PathVariable Long returnId) {
        ApiResponseDto<ReturnRequestDto> response = returnService.cancelReturn(returnId);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }
}
