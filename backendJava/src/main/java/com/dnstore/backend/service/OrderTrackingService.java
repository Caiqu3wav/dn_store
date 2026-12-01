package com.dnstore.backend.service;

import com.dnstore.backend.dto.CustomerOrderDtos.TrackingEventView;
import com.dnstore.backend.exception.ConflictException;
import com.dnstore.backend.exception.ResourceNotFoundException;
import com.dnstore.backend.model.Order;
import com.dnstore.backend.model.OrderStatusAudit;
import com.dnstore.backend.model.OrderTrackingEvent;
import com.dnstore.backend.model.Payment;
import com.dnstore.backend.model.User;
import com.dnstore.backend.model.enums.OrderStatus;
import com.dnstore.backend.model.enums.Role;
import com.dnstore.backend.repository.FinancialBlockRepository;
import com.dnstore.backend.repository.OrderRepository;
import com.dnstore.backend.repository.OrderStatusAuditRepository;
import com.dnstore.backend.repository.OrderTrackingEventRepository;
import java.net.URI;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gerencia código de rastreio e eventos da linha do tempo de acompanhamento dos pedidos.
 */
@Service
@RequiredArgsConstructor
public class OrderTrackingService {

    private final OrderRepository orderRepository;
    private final OrderTrackingEventRepository trackingEventRepository;

    @Autowired(required = false)
    private OrderStatusAuditRepository auditRepository;

    @Autowired(required = false)
    private FinancialBlockRepository financialBlockRepository;

    public record TrackingUpdateCommand(
            String trackingCode,
            String carrierName,
            String trackingUrl,
            String note,
            boolean markAsShipped) {
    }

    public record AddEventCommand(
            String title,
            String description,
            String location) {
    }

    @Transactional
    public void recordOrderCreated(Order order) {
        if (order == null || order.getId() == null) {
            return;
        }
        saveEvent(
                order,
                OrderStatus.PENDING_PAYMENT.name(),
                "Pedido realizado",
                "Recebemos seu pedido. Aguardando confirmação do pagamento.",
                null,
                order.getUser() != null ? order.getUser().getEmail() : null,
                order.getCreatedAt() != null ? order.getCreatedAt() : LocalDateTime.now());
    }

    @Transactional
    public void recordStatusChange(Order order, OrderStatus previous, OrderStatus next, String actor) {
        if (order == null || order.getId() == null || next == null) {
            return;
        }
        if (previous == next) {
            return;
        }
        String title;
        String description;
        switch (next) {
            case PAID -> {
                title = "Pagamento confirmado";
                description = "Pagamento aprovado. Seu pedido seguirá para preparação.";
            }
            case PROCESSING -> {
                title = "Em preparação";
                description = "Estamos separando e embalando os itens do seu pedido.";
            }
            case SHIPPED -> {
                title = "Pedido enviado";
                description = hasText(order.getTrackingCode())
                        ? "Pedido despachado. Código de rastreio: " + order.getTrackingCode() + "."
                        : "Seu pedido foi despachado para entrega.";
            }
            case DELIVERED -> {
                title = "Pedido entregue";
                description = "Entrega concluída. Obrigado por comprar na DN Store!";
            }
            case CANCELLED -> {
                title = "Pedido cancelado";
                description = "Este pedido foi cancelado.";
            }
            case EXPIRED -> {
                title = "Pedido expirado";
                description = "O prazo para pagamento encerrou e os itens retornaram ao estoque.";
            }
            case PAYMENT_FAILED -> {
                title = "Pagamento não aprovado";
                description = "Houve uma falha na tentativa de pagamento.";
            }
            case PAYMENT_REVIEW -> {
                title = "Pagamento em análise";
                description = "Nossa equipe está analisando o pagamento deste pedido.";
            }
            default -> {
                title = "Status atualizado";
                description = null;
            }
        }
        saveEvent(order, next.name(), title, description, null, actor, LocalDateTime.now());
    }

    @Transactional
    public Order updateTracking(UUID orderId, TrackingUpdateCommand command, User actor) {
        if (actor == null || actor.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Apenas administradores podem atualizar o rastreio.");
        }
        if (command == null) {
            throw new IllegalArgumentException("Dados de rastreio são obrigatórios.");
        }

        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido não encontrado."));

        String trackingCode = trimToNull(command.trackingCode(), 100);
        String carrierName = trimToNull(command.carrierName(), 100);
        String trackingUrl = validateOptionalHttpUrl(trimToNull(command.trackingUrl(), 500));
        String note = trimToNull(command.note(), 300);

        if (trackingCode == null && !command.markAsShipped()) {
            throw new IllegalArgumentException("Informe o código de rastreio ou marque o pedido como enviado.");
        }

        String previousStatus = order.getStatus();
        OrderStatus currentStatus = OrderStatus.valueOf(previousStatus);

        if (command.markAsShipped() && currentStatus != OrderStatus.SHIPPED) {
            if (order.isStockReleased()) {
                throw new ConflictException(
                        "O estoque deste pedido já foi devolvido (cancelado ou expirado); ele não pode seguir para envio.");
            }
            if (financialBlockRepository != null && financialBlockRepository.existsByOrder_IdAndActiveTrue(orderId)) {
                throw new ConflictException("O pedido possui um bloqueio financeiro ativo e requer reconciliação.");
            }
            if (!currentStatus.canAdminTransitionTo(OrderStatus.SHIPPED)) {
                throw new ConflictException(
                        "Não é possível enviar o pedido a partir do status " + previousStatus + ".");
            }
            order.setStatus(OrderStatus.SHIPPED.name());
            if (order.getShippedAt() == null) {
                order.setShippedAt(LocalDateTime.now());
            }
        }

        if (trackingCode != null) {
            order.setTrackingCode(trackingCode);
        }
        if (carrierName != null) {
            order.setCarrierName(carrierName);
        }
        if (trackingUrl != null || command.trackingUrl() != null) {
            order.setTrackingUrl(trackingUrl);
        }
        order.setTrackingUpdatedAt(LocalDateTime.now());

        Order saved = orderRepository.save(order);

        if (auditRepository != null) {
            OrderStatusAudit audit = new OrderStatusAudit();
            audit.setOrder(saved);
            audit.setActor(actor);
            audit.setChangeType(OrderStatusAudit.TRACKING_UPDATE);
            audit.setPreviousStatus(previousStatus);
            audit.setNewStatus(saved.getStatus());
            audit.setReason(buildAuditReason(trackingCode, carrierName, note));
            audit.setCreatedAt(LocalDateTime.now());
            auditRepository.save(audit);
        }

        String eventTitle = command.markAsShipped() && !OrderStatus.SHIPPED.name().equals(previousStatus)
                ? "Pedido enviado"
                : "Rastreio atualizado";
        StringBuilder desc = new StringBuilder();
        if (carrierName != null) {
            desc.append("Transportadora: ").append(carrierName).append(". ");
        }
        if (trackingCode != null) {
            desc.append("Código de rastreio: ").append(trackingCode).append(".");
        }
        if (note != null) {
            if (!desc.isEmpty()) {
                desc.append(" ");
            }
            desc.append(note);
        }
        saveEvent(
                saved,
                saved.getStatus(),
                eventTitle,
                desc.isEmpty() ? "Informações de envio atualizadas pela loja." : desc.toString().trim(),
                null,
                actor.getEmail(),
                LocalDateTime.now());

        return saved;
    }

    @Transactional
    public TrackingEventView addTrackingEvent(UUID orderId, AddEventCommand command, User actor) {
        if (actor == null || actor.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Apenas administradores podem registrar eventos de rastreio.");
        }
        String title = command == null ? null : trimToNull(command.title(), 150);
        if (title == null) {
            throw new IllegalArgumentException("O título da atualização é obrigatório.");
        }
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido não encontrado."));

        OrderTrackingEvent saved = saveEvent(
                order,
                order.getStatus(),
                title,
                trimToNull(command.description(), 500),
                trimToNull(command.location(), 150),
                actor.getEmail(),
                LocalDateTime.now());
        order.setTrackingUpdatedAt(saved.getOccurredAt());
        orderRepository.save(order);
        return toView(saved);
    }

    @Transactional(readOnly = true)
    public List<TrackingEventView> timelineForOrder(Order order, Payment latestPayment) {
        List<OrderTrackingEvent> persisted = trackingEventRepository.findByOrder_IdOrderByOccurredAtAsc(order.getId());
        if (!persisted.isEmpty()) {
            return persisted.stream().map(OrderTrackingService::toView).toList();
        }
        return synthesizeLegacyTimeline(order, latestPayment);
    }

    private List<TrackingEventView> synthesizeLegacyTimeline(Order order, Payment latestPayment) {
        List<TrackingEventView> events = new ArrayList<>();
        LocalDateTime createdAt = order.getCreatedAt() != null ? order.getCreatedAt() : LocalDateTime.now();
        events.add(new TrackingEventView(
                null,
                OrderStatus.PENDING_PAYMENT.name(),
                "Pedido realizado",
                "Recebemos seu pedido.",
                null,
                createdAt));

        OrderStatus current;
        try {
            current = OrderStatus.valueOf(order.getStatus());
        } catch (IllegalArgumentException ex) {
            return events;
        }

        if (current == OrderStatus.PAID || current.isLogisticsStatus()) {
            LocalDateTime paidAt = latestPayment != null && latestPayment.getPaidAt() != null
                    ? latestPayment.getPaidAt()
                    : createdAt;
            events.add(new TrackingEventView(
                    null,
                    OrderStatus.PAID.name(),
                    "Pagamento confirmado",
                    "Pagamento aprovado pela loja.",
                    null,
                    paidAt));
        }
        if (current == OrderStatus.PROCESSING) {
            events.add(new TrackingEventView(
                    null,
                    OrderStatus.PROCESSING.name(),
                    "Em preparação",
                    "Estamos separando e embalando os itens do seu pedido.",
                    null,
                    order.getTrackingUpdatedAt() != null ? order.getTrackingUpdatedAt() : createdAt));
        }
        if (current == OrderStatus.SHIPPED || current == OrderStatus.DELIVERED) {
            LocalDateTime shippedAt = order.getShippedAt() != null ? order.getShippedAt() : createdAt;
            events.add(new TrackingEventView(
                    null,
                    OrderStatus.SHIPPED.name(),
                    "Pedido enviado",
                    hasText(order.getTrackingCode())
                            ? "Código de rastreio: " + order.getTrackingCode() + "."
                            : "Pedido despachado para entrega.",
                    null,
                    shippedAt));
        }
        if (current == OrderStatus.DELIVERED) {
            LocalDateTime deliveredAt = order.getDeliveredAt() != null ? order.getDeliveredAt() : createdAt;
            events.add(new TrackingEventView(
                    null,
                    OrderStatus.DELIVERED.name(),
                    "Pedido entregue",
                    "Entrega concluída.",
                    null,
                    deliveredAt));
        }
        if (current == OrderStatus.CANCELLED || current == OrderStatus.EXPIRED
                || current == OrderStatus.PAYMENT_FAILED || current == OrderStatus.PAYMENT_REVIEW) {
            events.add(new TrackingEventView(
                    null,
                    current.name(),
                    switch (current) {
                        case CANCELLED -> "Pedido cancelado";
                        case EXPIRED -> "Pedido expirado";
                        case PAYMENT_FAILED -> "Pagamento não aprovado";
                        case PAYMENT_REVIEW -> "Pagamento em análise";
                        default -> "Status atualizado";
                    },
                    null,
                    null,
                    createdAt));
        }
        return events;
    }

    private OrderTrackingEvent saveEvent(
            Order order,
            String status,
            String title,
            String description,
            String location,
            String actor,
            LocalDateTime occurredAt) {
        OrderTrackingEvent event = new OrderTrackingEvent();
        event.setOrder(order);
        event.setStatus(status);
        event.setTitle(title);
        event.setDescription(description);
        event.setLocation(location);
        event.setOccurredAt(occurredAt);
        event.setCreatedBy(actor);
        return trackingEventRepository.save(event);
    }

    private static TrackingEventView toView(OrderTrackingEvent event) {
        return new TrackingEventView(
                event.getId(),
                event.getStatus(),
                event.getTitle(),
                event.getDescription(),
                event.getLocation(),
                event.getOccurredAt());
    }

    private static String buildAuditReason(String trackingCode, String carrierName, String note) {
        List<String> parts = new ArrayList<>();
        if (carrierName != null) {
            parts.add("Transportadora: " + carrierName);
        }
        if (trackingCode != null) {
            parts.add("Rastreio: " + trackingCode);
        }
        if (note != null) {
            parts.add(note);
        }
        if (parts.isEmpty()) {
            return "Pedido marcado como enviado.";
        }
        String joined = String.join(" | ", parts);
        return joined.length() > 500 ? joined.substring(0, 500) : joined;
    }

    private static String validateOptionalHttpUrl(String value) {
        if (value == null) {
            return null;
        }
        URI uri;
        try {
            uri = URI.create(value);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("URL de rastreio inválida.");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if ((!"http".equals(scheme) && !"https".equals(scheme)) || uri.getHost() == null || uri.getHost().isBlank()) {
            throw new IllegalArgumentException("A URL de rastreio deve começar com http:// ou https://.");
        }
        return value;
    }

    private static String trimToNull(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
