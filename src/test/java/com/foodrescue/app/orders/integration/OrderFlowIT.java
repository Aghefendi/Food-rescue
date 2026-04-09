package com.foodrescue.app.orders.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.foodrescue.app.AbstractIntegrationIT;
import com.foodrescue.app.orders.domain.OrderStatus;
import com.foodrescue.app.orders.dto.ReserveOrderResponse;
import com.foodrescue.app.orders.service.OrderReserveService;
import com.foodrescue.app.orders.service.ReserveOrderCommand;
import com.foodrescue.app.shared.exception.ConflictException;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class OrderFlowIT extends AbstractIntegrationIT {

    @Autowired
    private OrderReserveService orderReserveService;

    private long merchantUserId;
    private long customerUserId;
    private long storeId;

    @BeforeEach
    void setUpData() {
        merchantUserId = insertUser("+100001000001", "MERCHANT");
        customerUserId = insertUser("+100002000001", "CUSTOMER");
        storeId = insertStoreWithLocation(
            "Test Firin", "Test Firin", "BAKERY", "ADANA",
            37.0, 35.32, "ACTIVE");
        insertMerchantMember(storeId, merchantUserId, "OWNER");
    }

    @Test
    void shouldReserveBatchSuccessfully() {
        OffsetDateTime tomorrow = OffsetDateTime.now().plusDays(1);
        long batchId = insertPublishedBatch(storeId, merchantUserId, BigDecimal.valueOf(49.90), 5,
            tomorrow, tomorrow.plusHours(2), tomorrow.minusMinutes(30));

        ReserveOrderResponse response = orderReserveService.reserve(
            new ReserveOrderCommand(batchId, customerUserId, UUID.randomUUID().toString())
        );

        assertThat(response.orderId()).isNotNull();
        assertThat(response.batchId()).isEqualTo(batchId);
        assertThat(response.customerUserId()).isEqualTo(customerUserId);
        assertThat(response.status()).isEqualTo(OrderStatus.PAYMENT_PENDING);
        assertThat(response.unitPrice()).isEqualByComparingTo(BigDecimal.valueOf(49.90));
        assertThat(response.reserveExpiresAt()).isAfter(OffsetDateTime.now());

        // Verify stock decremented in DB
        Integer reservedQty = jdbcTemplate.queryForObject(
            "SELECT reserved_qty FROM surprise_bag_batches WHERE id = ?", Integer.class, batchId);
        assertThat(reservedQty).isEqualTo(1);
    }

    @Test
    void shouldReturnSameResponseForIdempotentReserve() {
        OffsetDateTime tomorrow = OffsetDateTime.now().plusDays(1);
        long batchId = insertPublishedBatch(storeId, merchantUserId, BigDecimal.valueOf(49.90), 5,
            tomorrow, tomorrow.plusHours(2), tomorrow.minusMinutes(30));

        String idempotencyKey = UUID.randomUUID().toString();
        ReserveOrderResponse first = orderReserveService.reserve(
            new ReserveOrderCommand(batchId, customerUserId, idempotencyKey)
        );
        ReserveOrderResponse second = orderReserveService.reserve(
            new ReserveOrderCommand(batchId, customerUserId, idempotencyKey)
        );

        assertThat(second.orderId()).isEqualTo(first.orderId());

        // Stock should only be decremented once
        Integer reservedQty = jdbcTemplate.queryForObject(
            "SELECT reserved_qty FROM surprise_bag_batches WHERE id = ?", Integer.class, batchId);
        assertThat(reservedQty).isEqualTo(1);
    }

    @Test
    void shouldPreventOversellWithConcurrentReserves() throws Exception {
        OffsetDateTime tomorrow = OffsetDateTime.now().plusDays(1);
        long batchId = insertPublishedBatch(storeId, merchantUserId, BigDecimal.valueOf(49.90), 1,
            tomorrow, tomorrow.plusHours(2), tomorrow.minusMinutes(30));

        int concurrentAttempts = 5;
        ExecutorService executor = Executors.newFixedThreadPool(concurrentAttempts);
        List<Future<ReserveOrderResponse>> futures = new ArrayList<>();

        // Create multiple customers
        List<Long> customers = new ArrayList<>();
        for (int i = 0; i < concurrentAttempts; i++) {
            customers.add(insertUser("+10000300000" + i, "CUSTOMER"));
        }

        for (int i = 0; i < concurrentAttempts; i++) {
            final int idx = i;
            futures.add(executor.submit(() ->
                orderReserveService.reserve(
                    new ReserveOrderCommand(batchId, customers.get(idx), UUID.randomUUID().toString())
                )
            ));
        }

        int successCount = 0;
        int conflictCount = 0;
        for (Future<ReserveOrderResponse> future : futures) {
            try {
                future.get();
                successCount++;
            } catch (Exception e) {
                if (e.getCause() instanceof ConflictException) {
                    conflictCount++;
                }
            }
        }
        executor.shutdown();

        // Exactly 1 should succeed, rest should get ConflictException
        assertThat(successCount).isEqualTo(1);
        assertThat(conflictCount).isEqualTo(concurrentAttempts - 1);

        // Verify stock integrity
        Integer reservedQty = jdbcTemplate.queryForObject(
            "SELECT reserved_qty FROM surprise_bag_batches WHERE id = ?", Integer.class, batchId);
        assertThat(reservedQty).isEqualTo(1);
    }

    @Test
    void shouldRejectReserveWhenBatchNotPublished() {
        OffsetDateTime tomorrow = OffsetDateTime.now().plusDays(1);
        long batchId = insertPublishedBatch(storeId, merchantUserId, BigDecimal.valueOf(49.90), 5,
            tomorrow, tomorrow.plusHours(2), tomorrow.minusMinutes(30));
        // Change status to DRAFT
        jdbcTemplate.update("UPDATE surprise_bag_batches SET status = 'DRAFT' WHERE id = ?", batchId);

        assertThatThrownBy(() -> orderReserveService.reserve(
            new ReserveOrderCommand(batchId, customerUserId, UUID.randomUUID().toString())
        )).isInstanceOf(ConflictException.class);
    }

    @Test
    void shouldCreateOrderEventsWithFKConstraints() {
        OffsetDateTime tomorrow = OffsetDateTime.now().plusDays(1);
        long batchId = insertPublishedBatch(storeId, merchantUserId, BigDecimal.valueOf(49.90), 5,
            tomorrow, tomorrow.plusHours(2), tomorrow.minusMinutes(30));

        ReserveOrderResponse response = orderReserveService.reserve(
            new ReserveOrderCommand(batchId, customerUserId, UUID.randomUUID().toString())
        );

        // Verify order_events FK to orders
        Integer eventCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM order_events WHERE order_id = ?", Integer.class, response.orderId());
        assertThat(eventCount).isGreaterThanOrEqualTo(1);

        // Verify order_reserve_requests linked
        Integer requestCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM order_reserve_requests WHERE order_id = ?", Integer.class, response.orderId());
        assertThat(requestCount).isEqualTo(1);
    }
}
