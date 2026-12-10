package com.amazon.mvp.service.impl;

import java.time.LocalDateTime;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Periodically releases expired checkout holds in production. */
@Component
class InventoryReservationCleanupTask {

    private final InventoryReservationCleanupService inventoryReservationCleanupService;

    InventoryReservationCleanupTask(InventoryReservationCleanupService inventoryReservationCleanupService) {
        this.inventoryReservationCleanupService = inventoryReservationCleanupService;
    }

    @Scheduled(fixedDelayString = "${app.inventory.cleanup-interval-ms:60000}")
    void cleanExpiredReservations() {
        inventoryReservationCleanupService.releaseExpiredReservations(LocalDateTime.now());
    }
}
