package com.dnstore.backend.model;

import com.fasterxml.jackson.annotation.JsonManagedReference;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.AllArgsConstructor;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "orders") // "order" é palavra reservada em SQL
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @JdbcTypeCode(java.sql.Types.VARCHAR)
    private UUID id;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @JsonManagedReference("order-items")
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<OrderItem> items; // Mudança de CartItem para OrderItem

    @Column(name = "total", nullable = false, precision = 10, scale = 2)
    private BigDecimal total;

    @Column(name = "shipping_cost", nullable = false, precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal shippingCost = BigDecimal.ZERO;

    @Column(name = "shipping_type", length = 100)
    private String shippingType;

    @Column(name = "shipping_service_id", length = 64)
    private String shippingServiceId;

    @Column(name = "shipping_source", length = 32)
    private String shippingSource;

    @JdbcTypeCode(java.sql.Types.VARCHAR)
    @Column(name = "shipping_quote_option_id", length = 36, unique = true)
    private UUID shippingQuoteOptionId;

    @Column(name = "shipping_deadline_days")
    private Integer shippingDeadlineDays;

    @Column(nullable = false, length = 50)
    private String status;

    @Column(name = "stock_released", nullable = false)
    private boolean stockReleased;

    /** Pagamento confirmado manualmente por um admin (não pelo Asaas). Detalhes em order_status_audit. */
    @Column(name = "manual_payment_confirmed", nullable = false)
    private boolean manualPaymentConfirmed;

    @Column(name = "tracking_code", length = 100)
    private String trackingCode;

    @Column(name = "carrier_name", length = 100)
    private String carrierName;

    @Column(name = "tracking_url", length = 500)
    private String trackingUrl;

    @Column(name = "tracking_updated_at")
    private LocalDateTime trackingUpdatedAt;

    @Column(name = "shipped_at")
    private LocalDateTime shippedAt;

    @Column(name = "delivered_at")
    private LocalDateTime deliveredAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "address_id", nullable = false)
    private Address address;

    @ManyToOne
    @JoinColumn(name = "coupon_id")
    private Coupon coupon;

    @Column(name = "discount_amount", precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        if (status == null) {
            status = "PENDING_PAYMENT";
        }
    }
}
