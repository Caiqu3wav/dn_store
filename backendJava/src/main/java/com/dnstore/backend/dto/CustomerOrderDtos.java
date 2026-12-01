package com.dnstore.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public final class CustomerOrderDtos {

    private CustomerOrderDtos() {
    }

    public record OrderItemView(
            UUID id,
            UUID productId,
            String productName,
            String imageUrl,
            String size,
            String color,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal subtotal) {
    }

    public record AddressView(
            String street,
            String number,
            String complement,
            String neighborhood,
            String city,
            String state,
            String zipCode) {
    }

    public record PaymentSummaryView(
            UUID id,
            String status,
            String paymentMethod,
            Integer installments,
            BigDecimal amount,
            LocalDateTime paidAt,
            boolean canResumePayment,
            String pixQrCode,
            String pixCopyPaste,
            String boletoUrl,
            String boletoBarcode) {
    }

    public record TrackingEventView(
            UUID id,
            String status,
            String title,
            String description,
            String location,
            LocalDateTime occurredAt) {
    }

    public record CustomerOrderSummary(
            UUID id,
            LocalDateTime createdAt,
            String status,
            BigDecimal total,
            BigDecimal shippingCost,
            String shippingType,
            Integer shippingDeadlineDays,
            String carrierName,
            String trackingCode,
            String trackingUrl,
            int itemCount,
            List<OrderItemView> itemsPreview) {
    }

    public record CustomerOrderDetail(
            UUID id,
            LocalDateTime createdAt,
            String status,
            BigDecimal itemsSubtotal,
            BigDecimal shippingCost,
            BigDecimal discountAmount,
            String couponCode,
            BigDecimal total,
            String shippingType,
            Integer shippingDeadlineDays,
            String carrierName,
            String trackingCode,
            String trackingUrl,
            LocalDateTime trackingUpdatedAt,
            LocalDateTime shippedAt,
            LocalDateTime deliveredAt,
            boolean manualPaymentConfirmed,
            AddressView address,
            List<OrderItemView> items,
            PaymentSummaryView payment,
            List<TrackingEventView> timeline) {
    }
}
