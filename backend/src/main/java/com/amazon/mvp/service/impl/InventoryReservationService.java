package com.amazon.mvp.service.impl;

import com.amazon.mvp.entity.InventoryReservation;
import com.amazon.mvp.entity.Order;
import com.amazon.mvp.entity.OrderItem;
import com.amazon.mvp.enums.InventoryReservationStatus;
import com.amazon.mvp.enums.OrderStatus;
import com.amazon.mvp.enums.PaymentStatus;
import com.amazon.mvp.exception.BusinessConflictException;
import com.amazon.mvp.repository.InventoryReservationRepository;
import com.amazon.mvp.repository.OrderRepository;
import com.amazon.mvp.repository.PaymentTransactionRepository;
import com.amazon.mvp.repository.ProductRepository;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Owns the transactional lifecycle of checkout inventory holds and their audit rows. */
@Service
public class InventoryReservationService {

    private static final Collection<InventoryReservationStatus> ACTIVE = List.of(InventoryReservationStatus.ACTIVE);

    private final InventoryReservationRepository reservationRepository;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final PaymentTransactionRepository paymentRepository;

    InventoryReservationService(
            InventoryReservationRepository reservationRepository,
            ProductRepository productRepository,
            OrderRepository orderRepository,
            PaymentTransactionRepository paymentRepository) {
        this.reservationRepository = reservationRepository;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
    }

    /** Reserves each product in identifier order and records one auditable hold per order line. */
    @Transactional(propagation = Propagation.MANDATORY)
    void createReservations(Order order, LocalDateTime expiresAt) {
        createReservations(order, expiresAt, List.of());
    }

    private void createReservations(
            Order order, LocalDateTime expiresAt, List<InventoryReservation> priorReservations) {
        Map<Long, Integer> quantitiesByProduct = quantitiesByProduct(order);
        for (Map.Entry<Long, Integer> entry : quantitiesByProduct.entrySet()) {
            if (productRepository.reserveStockIfAvailable(entry.getKey(), entry.getValue()) != 1) {
                throw new BusinessConflictException("Insufficient stock to reserve all order items");
            }
        }

        Map<Long, InventoryReservation> priorByOrderItemId = new HashMap<>();
        priorReservations.forEach(reservation ->
                priorByOrderItemId.put(reservation.getOrderItem().getId(), reservation));
        List<InventoryReservation> reservationsToSave = new java.util.ArrayList<>();
        for (OrderItem item : order.getItems().stream().sorted(Comparator.comparing(OrderItem::getId)).toList()) {
            InventoryReservation reservation = priorByOrderItemId.remove(item.getId());
            if (reservation == null) {
                reservation = InventoryReservation.builder()
                        .order(order)
                        .orderItem(item)
                        .product(item.getProduct())
                        .quantity(item.getQuantity())
                        .build();
            } else if (reservation.getStatus() != InventoryReservationStatus.RELEASED
                    || !Objects.equals(reservation.getOrder().getId(), order.getId())
                    || !Objects.equals(reservation.getProduct().getId(), item.getProduct().getId())
                    || reservation.getQuantity() != item.getQuantity()) {
                throw new IllegalStateException("Prior inventory reservation does not match immutable order items");
            }
            reservation.setStatus(InventoryReservationStatus.ACTIVE);
            reservation.setExpiresAt(expiresAt);
            reservation.setResolvedAt(null);
            reservationsToSave.add(reservation);
        }
        if (!priorByOrderItemId.isEmpty()) {
            throw new IllegalStateException("Prior inventory reservation has no matching immutable order item");
        }
        reservationRepository.saveAll(reservationsToSave);
        order.setInventoryReservationExpiresAt(expiresAt);
        orderRepository.save(order);
    }

    /** Extends a live hold to the payment challenge deadline or reacquires all stock after release/expiry. */
    @Transactional(propagation = Propagation.MANDATORY)
    void ensureReservation(Order order, LocalDateTime expiresAt, LocalDateTime now) {
        List<InventoryReservation> priorReservations = reservationRepository.findByOrderIdForUpdate(order.getId());
        List<InventoryReservation> active = priorReservations.stream()
                .filter(reservation -> reservation.getStatus() == InventoryReservationStatus.ACTIVE)
                .toList();
        if (!active.isEmpty() && active.stream().anyMatch(reservation -> !reservation.getExpiresAt().isAfter(now))) {
            release(order, active, now);
            active = List.of();
        }
        if (active.isEmpty()) {
            if (order.getInventoryReservationExpiresAt() != null
                    || priorReservations.stream().anyMatch(
                            reservation -> reservation.getStatus() != InventoryReservationStatus.RELEASED)) {
                throw new IllegalStateException("Order reservation state is inconsistent with its inventory holds");
            }
            if (!priorReservations.isEmpty()) {
                verifyReservationMatchesOrder(order, priorReservations);
            }
            createReservations(order, expiresAt, priorReservations);
            return;
        }
        verifyReservationMatchesOrder(order, active);
        active.forEach(reservation -> reservation.setExpiresAt(expiresAt));
        reservationRepository.saveAll(active);
        order.setInventoryReservationExpiresAt(expiresAt);
        orderRepository.save(order);
    }

    /** Returns true when the order's currently active hold is past its deadline. */
    @Transactional(propagation = Propagation.MANDATORY)
    boolean isReservationExpired(Order order, LocalDateTime now) {
        List<InventoryReservation> active = lockActive(order);
        return active.isEmpty() || active.stream().anyMatch(reservation -> !reservation.getExpiresAt().isAfter(now));
    }

    /** Converts active reserved quantities into sold quantities exactly once. */
    @Transactional(propagation = Propagation.MANDATORY)
    boolean consume(Order order, LocalDateTime now) {
        List<InventoryReservation> active = lockActive(order);
        if (active.isEmpty()) {
            throw new IllegalStateException("Pending order has no active inventory reservations");
        }
        if (active.stream().anyMatch(reservation -> !reservation.getExpiresAt().isAfter(now))) {
            release(order, active, now);
            return false;
        }
        verifyReservationMatchesOrder(order, active);
        for (Map.Entry<Long, Integer> entry : quantitiesByReservation(active).entrySet()) {
            if (productRepository.consumeReservedStock(entry.getKey(), entry.getValue()) != 1) {
                throw new BusinessConflictException("Reserved inventory is no longer available for settlement");
            }
        }
        active.forEach(reservation -> {
            reservation.setStatus(InventoryReservationStatus.CONSUMED);
            reservation.setResolvedAt(now);
        });
        reservationRepository.saveAll(active);
        order.setInventoryReservationExpiresAt(null);
        orderRepository.save(order);
        return true;
    }

    /** Releases unpaid holds or returns consumed stock after a settled order is cancelled. */
    @Transactional(propagation = Propagation.MANDATORY)
    void releaseOrRestock(Order order, LocalDateTime now) {
        List<InventoryReservation> active = lockActive(order);
        if (!active.isEmpty()) {
            release(order, active, now);
        }

        List<InventoryReservation> consumed = reservationRepository.findByOrderIdAndStatusInForUpdate(
                order.getId(), List.of(InventoryReservationStatus.CONSUMED));
        for (Map.Entry<Long, Integer> entry : quantitiesByReservation(consumed).entrySet()) {
            productRepository.incrementStock(entry.getKey(), entry.getValue());
        }
        consumed.forEach(reservation -> {
            reservation.setStatus(InventoryReservationStatus.RESTOCKED);
            reservation.setResolvedAt(now);
        });
        reservationRepository.saveAll(consumed);
        order.setInventoryReservationExpiresAt(null);
        orderRepository.save(order);
    }

    /** Processes a single expired order in its own transaction to bound row-lock duration. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean releaseExpiredReservation(Long orderId, LocalDateTime now) {
        Order order = orderRepository.findByIdForUpdate(orderId).orElse(null);
        if (order == null || order.getStatus() != OrderStatus.PAYMENT_PENDING
                || order.getInventoryReservationExpiresAt() == null
                || order.getInventoryReservationExpiresAt().isAfter(now)) {
            return false;
        }
        List<InventoryReservation> active = lockActive(order);
        if (active.isEmpty() || active.stream().anyMatch(r -> r.getExpiresAt().isAfter(now))) {
            return false;
        }
        for (var payment : paymentRepository.findByOrderIdAndStatusInForUpdate(
                orderId, List.of(PaymentStatus.INITIATED, PaymentStatus.OTP_REQUIRED))) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason("Inventory reservation expired before payment completed");
            payment.setProcessedAt(now);
            paymentRepository.save(payment);
        }
        release(order, active, now);
        order.setStatusNote("Inventory reservation expired; initiate checkout again to retry payment");
        orderRepository.save(order);
        return true;
    }

    private void release(Order order, List<InventoryReservation> reservations, LocalDateTime now) {
        for (Map.Entry<Long, Integer> entry : quantitiesByReservation(reservations).entrySet()) {
            if (productRepository.releaseReservedStock(entry.getKey(), entry.getValue()) != 1) {
                throw new IllegalStateException("Active reservation exceeds the product reserved stock counter");
            }
        }
        reservations.forEach(reservation -> {
            reservation.setStatus(InventoryReservationStatus.RELEASED);
            reservation.setResolvedAt(now);
        });
        reservationRepository.saveAll(reservations);
        order.setInventoryReservationExpiresAt(null);
        orderRepository.save(order);
    }

    private List<InventoryReservation> lockActive(Order order) {
        return reservationRepository.findByOrderIdAndStatusInForUpdate(order.getId(), ACTIVE);
    }

    private void verifyReservationMatchesOrder(Order order, List<InventoryReservation> reservations) {
        Map<Long, OrderItem> expectedByOrderItemId = new HashMap<>();
        for (OrderItem item : order.getItems()) {
            expectedByOrderItemId.put(item.getId(), item);
        }
        if (expectedByOrderItemId.size() != reservations.size()) {
            throw new IllegalStateException("Inventory reservation rows do not match immutable order items");
        }
        for (InventoryReservation reservation : reservations) {
            OrderItem item = expectedByOrderItemId.remove(reservation.getOrderItem().getId());
            if (item == null
                    || !Objects.equals(reservation.getOrder().getId(), order.getId())
                    || !Objects.equals(reservation.getProduct().getId(), item.getProduct().getId())
                    || reservation.getQuantity() != item.getQuantity()) {
                throw new IllegalStateException("Inventory reservation rows do not match immutable order items");
            }
        }
        if (!expectedByOrderItemId.isEmpty()) {
            throw new IllegalStateException("Inventory reservation rows do not match immutable order items");
        }
    }

    private Map<Long, Integer> quantitiesByProduct(Order order) {
        Map<Long, Integer> quantities = new TreeMap<>();
        order.getItems().forEach(item -> quantities.merge(item.getProduct().getId(), item.getQuantity(), Integer::sum));
        return quantities;
    }

    private Map<Long, Integer> quantitiesByReservation(List<InventoryReservation> reservations) {
        Map<Long, Integer> quantities = new TreeMap<>();
        reservations.forEach(reservation -> quantities.merge(
                reservation.getProduct().getId(), reservation.getQuantity(), Integer::sum));
        return quantities;
    }
}
