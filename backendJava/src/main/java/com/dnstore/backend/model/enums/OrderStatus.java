package com.dnstore.backend.model.enums;

import java.util.List;
import java.util.Map;
import java.util.Set;

public enum OrderStatus {
    PENDING_PAYMENT,
    PAID,
    PAYMENT_FAILED,
    PROCESSING,
    SHIPPED,
    DELIVERED,
    CANCELLED,
    EXPIRED,
    PAYMENT_REVIEW;

    /**
     * Pedidos com pagamento efetivamente confirmado (pelo Asaas ou manualmente por um admin).
     * Fora daqui ficam pendentes, falhos, expirados, cancelados e em revisão de pagamento.
     */
    public static final List<String> REVENUE_STATUSES = List.of(
            PAID.name(), PROCESSING.name(), SHIPPED.name(), DELIVERED.name());

    private static final Map<OrderStatus, Set<OrderStatus>> ADMIN_ALLOWED_TRANSITIONS = Map.of(
            PENDING_PAYMENT, Set.of(CANCELLED),
            PAYMENT_FAILED, Set.of(CANCELLED),
            PAID, Set.of(PROCESSING, SHIPPED, DELIVERED),
            PROCESSING, Set.of(SHIPPED, DELIVERED),
            SHIPPED, Set.of(DELIVERED),
            DELIVERED, Set.of(),
            CANCELLED, Set.of(),
            EXPIRED, Set.of(),
            PAYMENT_REVIEW, Set.of(PROCESSING, SHIPPED, DELIVERED)
    );

    public boolean canAdminTransitionTo(OrderStatus target) {
        if (target == null) {
            return false;
        }
        if (this == target) {
            return true;
        }
        return ADMIN_ALLOWED_TRANSITIONS.getOrDefault(this, Set.of()).contains(target);
    }

    public boolean isLogisticsStatus() {
        return this == PROCESSING || this == SHIPPED || this == DELIVERED;
    }
}