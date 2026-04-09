package com.foodrescue.app.payments.dto;

import com.foodrescue.app.orders.domain.OrderStatus;
import com.foodrescue.app.payments.domain.PaymentAttemptStatus;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Iyzico webhook processing result")
public record IyzicoCallbackResponse(
    @Schema(example = "101") Long orderId,
    OrderStatus orderStatus,
    PaymentAttemptStatus paymentStatus,
    @Schema(description = "Whether the callback was actually processed (false if duplicate)") boolean processed
) {
}
