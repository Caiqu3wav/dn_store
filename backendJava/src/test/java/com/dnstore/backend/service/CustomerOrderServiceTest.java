package com.dnstore.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.dnstore.backend.dto.CustomerOrderDtos.CustomerOrderDetail;
import com.dnstore.backend.dto.CustomerOrderDtos.TrackingEventView;
import com.dnstore.backend.exception.ResourceNotFoundException;
import com.dnstore.backend.model.Address;
import com.dnstore.backend.model.Order;
import com.dnstore.backend.model.OrderItem;
import com.dnstore.backend.model.Payment;
import com.dnstore.backend.model.PhysicalProduct;
import com.dnstore.backend.model.ProductImage;
import com.dnstore.backend.model.ProductVariant;
import com.dnstore.backend.repository.OrderRepository;
import com.dnstore.backend.repository.PaymentRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CustomerOrderServiceTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private OrderTrackingService trackingService;

    @InjectMocks
    private CustomerOrderService service;

    @Test
    void detailForCustomer_returnsItemsAddressPaymentAndTimeline() {
        UUID userId = UUID.randomUUID();
        Order order = sampleOrder(userId, "PENDING_PAYMENT");
        Payment payment = new Payment();
        payment.setId(UUID.randomUUID());
        payment.setStatus("PENDING");
        payment.setPaymentMethod("PIX");
        payment.setAmount(order.getTotal());
        payment.setPixQrCode("base64-qr");
        payment.setPixCopyPaste("000201pix");

        when(orderRepository.findByIdAndUser_Id(order.getId(), userId)).thenReturn(Optional.of(order));
        when(paymentRepository.findByOrder_IdOrderByAttemptNumberDesc(order.getId())).thenReturn(List.of(payment));
        when(trackingService.timelineForOrder(order, payment)).thenReturn(List.of(
                new TrackingEventView(UUID.randomUUID(), "PENDING_PAYMENT", "Pedido realizado", null, null,
                        order.getCreatedAt())));

        CustomerOrderDetail detail = service.detailForCustomer(order.getId(), userId);

        assertThat(detail.items()).hasSize(1);
        assertThat(detail.items().get(0).imageUrl()).isEqualTo("https://cdn.example/img.jpg");
        assertThat(detail.itemsSubtotal()).isEqualByComparingTo("159.80");
        assertThat(detail.address().city()).isEqualTo("São José dos Campos");
        assertThat(detail.payment().canResumePayment()).isTrue();
        assertThat(detail.payment().pixCopyPaste()).isEqualTo("000201pix");
        assertThat(detail.timeline()).hasSize(1);
    }

    @Test
    void detailForCustomer_whenAlreadyPaid_hidesPixResumeSecrets() {
        UUID userId = UUID.randomUUID();
        Order order = sampleOrder(userId, "PAID");
        Payment payment = new Payment();
        payment.setId(UUID.randomUUID());
        payment.setStatus("PAID");
        payment.setPaymentMethod("PIX");
        payment.setAmount(order.getTotal());
        payment.setPaidAt(LocalDateTime.now());
        payment.setPixQrCode("base64-qr");
        payment.setPixCopyPaste("000201pix");

        when(orderRepository.findByIdAndUser_Id(order.getId(), userId)).thenReturn(Optional.of(order));
        when(paymentRepository.findByOrder_IdOrderByAttemptNumberDesc(order.getId())).thenReturn(List.of(payment));
        when(trackingService.timelineForOrder(order, payment)).thenReturn(List.of());

        CustomerOrderDetail detail = service.detailForCustomer(order.getId(), userId);

        assertThat(detail.payment().canResumePayment()).isFalse();
        assertThat(detail.payment().pixCopyPaste()).isNull();
        assertThat(detail.payment().pixQrCode()).isNull();
    }

    @Test
    void detailForCustomer_whenNotOwnedByUser_throwsResourceNotFound() {
        UUID orderId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();
        when(orderRepository.findByIdAndUser_Id(orderId, otherUserId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.detailForCustomer(orderId, otherUserId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private static Order sampleOrder(UUID userId, String status) {
        PhysicalProduct product = new PhysicalProduct();
        product.setId(UUID.randomUUID());
        product.setName("Camisa DN");
        product.setColor("Preto");
        ProductImage img = new ProductImage();
        img.setImageUrl("https://cdn.example/img.jpg");
        img.setMain(true);
        product.setImages(List.of(img));

        ProductVariant variant = new ProductVariant();
        variant.setId(UUID.randomUUID());
        variant.setProduct(product);
        variant.setSize("G");

        Address address = new Address();
        address.setStreet("Av. Central");
        address.setNumber("100");
        address.setCity("São José dos Campos");
        address.setState("SP");
        address.setZipCode("12245000");

        Order order = new Order();
        order.setId(UUID.randomUUID());
        order.setStatus(status);
        order.setCreatedAt(LocalDateTime.now().minusMinutes(10));
        order.setShippingCost(new BigDecimal("20.00"));
        order.setShippingType("Correios PAC");
        order.setShippingDeadlineDays(4);
        order.setDiscountAmount(BigDecimal.ZERO);
        order.setTotal(new BigDecimal("179.80"));
        order.setAddress(address);
        order.setItems(List.of(new OrderItem(order, variant, 2, new BigDecimal("79.90"))));
        return order;
    }
}
