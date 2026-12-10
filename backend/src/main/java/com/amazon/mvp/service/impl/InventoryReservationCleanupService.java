package com.amazon.mvp.service.impl;

import com.amazon.mvp.repository.InventoryReservationRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Selects expired orders in bounded batches and resolves each in an independent transaction. */
@Service
public class InventoryReservationCleanupService {

    private static final int EXPIRY_BATCH_SIZE = 100;

    private final InventoryReservationRepository reservationRepository;
    private final InventoryReservationService inventoryReservationService;

    InventoryReservationCleanupService(
            InventoryReservationRepository reservationRepository,
            InventoryReservationService inventoryReservationService) {
        this.reservationRepository = reservationRepository;
        this.inventoryReservationService = inventoryReservationService;
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public int releaseExpiredReservations(LocalDateTime now) {
        List<Long> expiredOrderIds = reservationRepository.findExpiredOrderIds(
                now, PageRequest.of(0, EXPIRY_BATCH_SIZE));
        int released = 0;
        for (Long orderId : expiredOrderIds) {
            if (inventoryReservationService.releaseExpiredReservation(orderId, now)) {
                released++;
            }
        }
        return released;
    }
}
