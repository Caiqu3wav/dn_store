package com.dnstore.backend.service;

import com.dnstore.backend.dto.CustomerOrderDtos.AddressView;
import com.dnstore.backend.dto.CustomerOrderDtos.CustomerOrderDetail;
import com.dnstore.backend.dto.CustomerOrderDtos.CustomerOrderSummary;
import com.dnstore.backend.dto.CustomerOrderDtos.OrderItemView;
import com.dnstore.backend.dto.CustomerOrderDtos.PaymentSummaryView;
import com.dnstore.backend.exception.ResourceNotFoundException;
import com.dnstore.backend.model.Address;
import com.dnstore.backend.model.Order;
import com.dnstore.backend.model.OrderItem;
import com.dnstore.backend.model.Payment;
import com.dnstore.backend.model.Product;
import com.dnstore.backend.model.ProductImage;
import com.dnstore.backend.model.ProductVariant;
import com.dnstore.backend.model.enums.OrderStatus;
import com.dnstore.backend.model.enums.PaymentStatus;
import com.dnstore.backend.repository.OrderRepository;
import com.dnstore.backend.repository.PaymentRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Monta visões seguras e completas de pedidos e rastreio para o cliente autenticado.
 */
@Service
@RequiredArgsConstructor
public class CustomerOrderService {

    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final OrderTrackingService trackingService;

    @Value("${payment.order-expiration-minutes:60}")
    private long orderExpirationMinutes = 60L;

    @Value("${payment.boleto-expiration-minutes:5760}")
    private long boletoExpirationMinutes = 5760L;

    @Transactional(readOnly = true)
    public List<CustomerOrderSummary> listForCustomer(UUID userId) {
        return orderRepository.findByUserIdOrderByCreatedAtDescIdAsc(userId).stream()
                .map(this::toSummary)
                .toList();
    }

    @Transactional(readOnly = true)
    public CustomerOrderDetail detailForCustomer(UUID orderId, UUID userId) {
        Order order = orderRepository.findByIdAndUser_Id(orderId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido não encontrado."));
        List<Payment> attempts = paymentRepository.findByOrder_IdOrderByAttemptNumberDesc(order.getId());
        Payment latestPayment = attempts.isEmpty() ? null : attempts.get(0);

        List<OrderItemView> items = mapItems(order.getItems());
        BigDecimal itemsSubtotal = items.stream()
                .map(OrderItemView::subtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new CustomerOrderDetail(
                order.getId(),
                order.getCreatedAt(),
                order.getStatus(),
                itemsSubtotal,
                order.getShippingCost(),
                order.getDiscountAmount(),
                order.getCoupon() != null ? order.getCoupon().getCode() : null,
                order.getTotal(),
                order.getShippingType(),
                order.getShippingDeadlineDays(),
                order.getCarrierName(),
                order.getTrackingCode(),
                order.getTrackingUrl(),
                order.getTrackingUpdatedAt(),
                order.getShippedAt(),
                order.getDeliveredAt(),
                order.isManualPaymentConfirmed(),
                toAddressView(order.getAddress()),
                items,
                toPaymentSummary(order, latestPayment),
                trackingService.timelineForOrder(order, latestPayment));
    }

    private CustomerOrderSummary toSummary(Order order) {
        List<OrderItemView> items = mapItems(order.getItems());
        int itemCount = items.stream().mapToInt(OrderItemView::quantity).sum();
        List<OrderItemView> preview = items.stream().limit(4).toList();
        return new CustomerOrderSummary(
                order.getId(),
                order.getCreatedAt(),
                order.getStatus(),
                order.getTotal(),
                order.getShippingCost(),
                order.getShippingType(),
                order.getShippingDeadlineDays(),
                order.getCarrierName(),
                order.getTrackingCode(),
                order.getTrackingUrl(),
                itemCount,
                preview);
    }

    private List<OrderItemView> mapItems(List<OrderItem> items) {
        if (items == null) {
            return List.of();
        }
        return items.stream().map(item -> {
            ProductVariant variant = item.getProductVariant();
            Product product = variant != null ? variant.getProduct() : null;
            BigDecimal unitPrice = item.getPrice() != null ? item.getPrice() : BigDecimal.ZERO;
            return new OrderItemView(
                    item.getId(),
                    product != null ? product.getId() : null,
                    product != null ? product.getName() : "Produto",
                    resolveMainImage(product),
                    variant != null ? variant.getSize() : null,
                    variant != null && variant.getColor() != null
                            ? variant.getColor()
                            : product != null ? product.getColor() : null,
                    item.getQuantity(),
                    unitPrice,
                    unitPrice.multiply(BigDecimal.valueOf(item.getQuantity())));
        }).toList();
    }

    private String resolveMainImage(Product product) {
        if (product == null || product.getImages() == null || product.getImages().isEmpty()) {
            return null;
        }
        return product.getImages().stream()
                .filter(ProductImage::isMain)
                .findFirst()
                .or(() -> product.getImages().stream().findFirst())
                .map(ProductImage::getImageUrl)
                .orElse(null);
    }

    private AddressView toAddressView(Address address) {
        if (address == null) {
            return null;
        }
        return new AddressView(
                address.getStreet(),
                address.getNumber(),
                address.getComplement(),
                address.getNeighborhood(),
                address.getCity(),
                address.getState(),
                address.getZipCode());
    }

    private PaymentSummaryView toPaymentSummary(Order order, Payment payment) {
        boolean orderPayable = OrderStatus.PENDING_PAYMENT.name().equals(order.getStatus())
                || OrderStatus.PAYMENT_FAILED.name().equals(order.getStatus());

        if (payment == null) {
            boolean withinWindow = order.getCreatedAt() != null
                    && order.getCreatedAt().isAfter(LocalDateTime.now().minusMinutes(orderExpirationMinutes));
            return orderPayable
                    ? new PaymentSummaryView(null, null, null, null, order.getTotal(), null, withinWindow,
                            null, null, null, null)
                    : null;
        }

        long windowMinutes = "BOLETO".equalsIgnoreCase(payment.getPaymentMethod())
                ? Math.max(orderExpirationMinutes, boletoExpirationMinutes)
                : orderExpirationMinutes;
        boolean withinWindow = order.getCreatedAt() != null
                && order.getCreatedAt().isAfter(LocalDateTime.now().minusMinutes(windowMinutes));

        boolean isPendingAttempt = PaymentStatus.PENDING.name().equals(payment.getStatus());
        boolean canResume = orderPayable && withinWindow && !order.isStockReleased();

        return new PaymentSummaryView(
                payment.getId(),
                payment.getStatus(),
                payment.getPaymentMethod(),
                payment.getInstallments(),
                payment.getAmount(),
                payment.getPaidAt(),
                canResume,
                canResume && isPendingAttempt ? payment.getPixQrCode() : null,
                canResume && isPendingAttempt ? payment.getPixCopyPaste() : null,
                canResume && isPendingAttempt ? payment.getBoletoUrl() : null,
                canResume && isPendingAttempt ? payment.getBoletoBarcode() : null);
    }
}
