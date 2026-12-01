package com.dnstore.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.dnstore.backend.dto.CustomerOrderDtos.TrackingEventView;
import com.dnstore.backend.exception.ConflictException;
import com.dnstore.backend.model.Order;
import com.dnstore.backend.model.OrderStatusAudit;
import com.dnstore.backend.model.OrderTrackingEvent;
import com.dnstore.backend.model.Payment;
import com.dnstore.backend.model.User;
import com.dnstore.backend.model.enums.Role;
import com.dnstore.backend.repository.FinancialBlockRepository;
import com.dnstore.backend.repository.OrderRepository;
import com.dnstore.backend.repository.OrderStatusAuditRepository;
import com.dnstore.backend.repository.OrderTrackingEventRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class OrderTrackingServiceTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private OrderTrackingEventRepository trackingEventRepository;
    @Mock
    private OrderStatusAuditRepository auditRepository;
    @Mock
    private FinancialBlockRepository financialBlockRepository;

    @InjectMocks
    private OrderTrackingService service;

    private User admin;
    private Order order;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "auditRepository", auditRepository);
        ReflectionTestUtils.setField(service, "financialBlockRepository", financialBlockRepository);

        admin = new User();
        admin.setId(UUID.randomUUID());
        admin.setName("Admin");
        admin.setEmail("admin@dnstore.com");
        admin.setRole(Role.ADMIN);

        order = new Order();
        order.setId(UUID.randomUUID());
        order.setStatus("PROCESSING");
        order.setCreatedAt(LocalDateTime.now().minusHours(2));
    }

    @Test
    void updateTracking_byAdminWithMarkAsShipped_updatesFieldsAndRecordsAuditAndEvent() {
        when(orderRepository.findByIdForUpdate(order.getId())).thenReturn(Optional.of(order));
        when(financialBlockRepository.existsByOrder_IdAndActiveTrue(order.getId())).thenReturn(false);
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(trackingEventRepository.save(any(OrderTrackingEvent.class))).thenAnswer(inv -> inv.getArgument(0));

        Order updated = service.updateTracking(
                order.getId(),
                new OrderTrackingService.TrackingUpdateCommand(
                        "BR123456789SP",
                        "Correios",
                        "https://rastreamento.correios.com.br/app/index.php",
                        "Postado na agência central",
                        true),
                admin);

        assertThat(updated.getStatus()).isEqualTo("SHIPPED");
        assertThat(updated.getTrackingCode()).isEqualTo("BR123456789SP");
        assertThat(updated.getCarrierName()).isEqualTo("Correios");
        assertThat(updated.getShippedAt()).isNotNull();
        verify(auditRepository).save(any(OrderStatusAudit.class));
        verify(trackingEventRepository).save(any(OrderTrackingEvent.class));
    }

    @Test
    void updateTracking_unpaidOrderCannotBeMarkedAsShipped() {
        order.setStatus("PENDING_PAYMENT");
        when(orderRepository.findByIdForUpdate(order.getId())).thenReturn(Optional.of(order));
        when(financialBlockRepository.existsByOrder_IdAndActiveTrue(order.getId())).thenReturn(false);

        assertThatThrownBy(() -> service.updateTracking(
                order.getId(),
                new OrderTrackingService.TrackingUpdateCommand("BR123", "Correios", null, null, true),
                admin))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void updateTracking_rejectsNonHttpTrackingUrl() {
        when(orderRepository.findByIdForUpdate(order.getId())).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> service.updateTracking(
                order.getId(),
                new OrderTrackingService.TrackingUpdateCommand("BR123", "Correios", "javascript:alert(1)", null, false),
                admin))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("http");
    }

    @Test
    void updateTracking_byRegularUser_throwsAccessDenied() {
        User user = new User();
        user.setRole(Role.USER);

        assertThatThrownBy(() -> service.updateTracking(
                order.getId(),
                new OrderTrackingService.TrackingUpdateCommand("BR123", "Correios", null, null, false),
                user))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void timelineForOrder_synthesizesLegacyEventsWhenTableIsEmpty() {
        order.setStatus("SHIPPED");
        order.setTrackingCode("BR999");
        order.setShippedAt(LocalDateTime.now().minusMinutes(10));
        Payment payment = new Payment();
        payment.setPaidAt(LocalDateTime.now().minusHours(1));

        when(trackingEventRepository.findByOrder_IdOrderByOccurredAtAsc(order.getId())).thenReturn(List.of());

        List<TrackingEventView> timeline = service.timelineForOrder(order, payment);

        assertThat(timeline).extracting(TrackingEventView::status)
                .containsExactly("PENDING_PAYMENT", "PAID", "SHIPPED");
    }
}
