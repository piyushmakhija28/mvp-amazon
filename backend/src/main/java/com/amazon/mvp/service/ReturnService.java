package com.amazon.mvp.service;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.dto.ReturnRequestDto;
import com.amazon.mvp.enums.ReturnStatus;
import com.amazon.mvp.form.ReturnDecisionForm;
import com.amazon.mvp.form.ReturnRequestCreateForm;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service contract managing customer return/exchange requests and administrative inspection/refund lifecycle.
 */
public interface ReturnService {

    /**
     * Submits a return or exchange request for eligible items in a delivered customer order.
     *
     * @param orderId target order identifier
     * @param form    validated return request payload
     * @return wrapped ReturnRequestDto with HTTP 201
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<ReturnRequestDto> createReturnRequest(Long orderId, ReturnRequestCreateForm form);

    /**
     * Lists paginated return requests owned by the currently authenticated customer.
     *
     * @param page zero-based page index
     * @param size page size
     * @return wrapped PageResponseDto of ReturnRequestDto
     */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<PageResponseDto<ReturnRequestDto>> listMyReturns(int page, int size);

    /**
     * Retrieves a single return request ensuring owner or ADMIN privileges.
     *
     * @param returnId return request identifier
     * @return wrapped ReturnRequestDto
     */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<ReturnRequestDto> getReturnById(Long returnId);

    /**
     * Cancels a pending customer return request before administrative approval.
     *
     * @param returnId return request identifier
     * @return wrapped updated ReturnRequestDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<ReturnRequestDto> cancelReturn(Long returnId);

    /**
     * Lists paginated return requests for store administrators with an optional status filter.
     *
     * @param status optional return status filter
     * @param page   zero-based page index
     * @param size   page size
     * @return wrapped PageResponseDto of ReturnRequestDto
     */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<PageResponseDto<ReturnRequestDto>> listAdminReturns(ReturnStatus status, int page, int size);

    /**
     * Advances a return request through the administrative approval, receipt/restock, and refund/exchange workflow.
     *
     * @param returnId return request identifier
     * @param form     validated administrative decision payload
     * @return wrapped updated ReturnRequestDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<ReturnRequestDto> processReturnDecision(Long returnId, ReturnDecisionForm form);
}
