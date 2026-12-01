package com.dnstore.backend.controller;

import com.dnstore.backend.dto.CustomerOrderDtos.TrackingEventView;
import com.dnstore.backend.model.Order;
import com.dnstore.backend.model.enums.Role;
import com.dnstore.backend.model.User;
import com.dnstore.backend.exception.ResourceNotFoundException;
import com.dnstore.backend.service.OrderService;
import com.dnstore.backend.service.OrderTrackingService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final OrderTrackingService orderTrackingService;

    @Autowired
    public OrderController(OrderService orderService, OrderTrackingService orderTrackingService) {
        this.orderService = orderService;
        this.orderTrackingService = orderTrackingService;
    }

    /** Compatibility constructor for focused controller unit tests. */
    public OrderController(OrderService orderService) {
        this(orderService, null);
    }

    @PostMapping("/shipping-quotes")
    public ResponseEntity<?> quoteShipping(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody ShippingQuoteRequest request) {
        return ResponseEntity.ok(orderService.quoteShipping(user, request.getZipCode()));
    }

    /**
     * Cria um novo pedido (Checkout).
     * POST /api/orders
     */
    @PostMapping
    public ResponseEntity<?> createOrder(@AuthenticationPrincipal User user, @RequestBody CheckoutRequest request) {
        OrderService.AddressData addressData = request.getAddressId() == null
                ? new OrderService.AddressData(
                        request.getStreet(), request.getNumber(), request.getComplement(),
                        request.getNeighborhood(), request.getCity(), request.getState(),
                        request.getZipCode())
                : null;

        Order order = orderService.checkout(
                user,
                addressData,
                request.getShippingOptionId(),
                request.getCouponCode(),
                request.getAddressId());
        log.info("order.created orderId={} userId={} total={}", order.getId(), user.getId(), order.getTotal());
        return ResponseEntity.status(201).body(order);
    }

    /**
     * GET /api/orders/{id}
     * Usuário só acessa o próprio pedido. ADMIN acessa qualquer um.
     */
    @GetMapping("/{id}")
    public ResponseEntity<?> getOrder(@PathVariable UUID id, @AuthenticationPrincipal User user) {
        Order order = (user.getRole() == Role.ADMIN
                ? orderService.findById(id)
                : orderService.findByIdAndUser(id, user.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Pedido não encontrado."));
        return ResponseEntity.ok(order);
    }

    /**
     * GET /api/orders/my
     * Lista os pedidos do usuário logado.
     */
    @GetMapping("/my")
    public ResponseEntity<List<Order>> myOrders(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(orderService.findByUser(user.getId()));
    }

    /** Teto de {@code limit} em GET /api/orders/all. */
    static final int MAX_ADMIN_ORDERS_LIMIT = 100;

    /**
     * GET /api/orders/all
     * Lista todos os pedidos (apenas ADMIN). Sem parâmetros, devolve a lista completa como sempre.
     * Parâmetros opcionais: {@code limit} (1 a 100) e {@code excludeStatus} (repetível); quando algum é
     * informado, os pedidos vêm do mais recente para o mais antigo.
     */
    @GetMapping("/all")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<Order>> listAll(
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) List<String> excludeStatus) {
        if (limit == null && (excludeStatus == null || excludeStatus.isEmpty())) {
            return ResponseEntity.ok(orderService.findAll());
        }
        if (limit != null && (limit < 1 || limit > MAX_ADMIN_ORDERS_LIMIT)) {
            throw new IllegalArgumentException("limit deve estar entre 1 e " + MAX_ADMIN_ORDERS_LIMIT + ".");
        }
        return ResponseEntity.ok(orderService.findRecent(limit, excludeStatus));
    }

    /**
     * PUT /api/orders/{id}/status
     * Atualiza o status do pedido (apenas ADMIN).
     */
    @PutMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> updateStatus(
            @PathVariable UUID id,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal User admin) {
        String status = body == null ? null : body.get("status");
        if (status == null || status.isBlank()) {
            throw new IllegalArgumentException("Status é obrigatório.");
        }
        String reason = body.get("reason");
        Order order = orderService.updateStatus(id, status, admin, reason)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido não encontrado."));
        log.info("order.status_updated orderId={} status={}", id, status);
        return ResponseEntity.ok(order);
    }

    /**
     * PUT /api/orders/{id}/tracking
     * Atualiza código de rastreio, transportadora e opcionalmente marca como enviado (apenas ADMIN).
     */
    @PutMapping("/{id}/tracking")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Order> updateTracking(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateTrackingRequest request,
            @AuthenticationPrincipal User admin) {
        Order updated = orderTrackingService.updateTracking(
                id,
                new OrderTrackingService.TrackingUpdateCommand(
                        request.trackingCode(),
                        request.carrierName(),
                        request.trackingUrl(),
                        request.note(),
                        Boolean.TRUE.equals(request.markAsShipped())),
                admin);
        return ResponseEntity.ok(updated);
    }

    /**
     * GET /api/orders/{id}/tracking-events
     * Lista eventos da linha do tempo do pedido (apenas ADMIN).
     */
    @GetMapping("/{id}/tracking-events")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<TrackingEventView>> listTrackingEvents(@PathVariable UUID id) {
        Order order = orderService.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido não encontrado."));
        return ResponseEntity.ok(orderTrackingService.timelineForOrder(order, null));
    }

    /**
     * POST /api/orders/{id}/tracking-events
     * Registra uma nova atualização manual de rastreio na linha do tempo do pedido (apenas ADMIN).
     */
    @PostMapping("/{id}/tracking-events")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<TrackingEventView> addTrackingEvent(
            @PathVariable UUID id,
            @Valid @RequestBody AddTrackingEventRequest request,
            @AuthenticationPrincipal User admin) {
        TrackingEventView created = orderTrackingService.addTrackingEvent(
                id,
                new OrderTrackingService.AddEventCommand(
                        request.title(),
                        request.description(),
                        request.location()),
                admin);
        return ResponseEntity.status(201).body(created);
    }

    public record UpdateTrackingRequest(
            @Size(max = 100) String trackingCode,
            @Size(max = 100) String carrierName,
            @Size(max = 500) String trackingUrl,
            @Size(max = 300) String note,
            Boolean markAsShipped) {
    }

    public record AddTrackingEventRequest(
            @NotBlank @Size(max = 150) String title,
            @Size(max = 500) String description,
            @Size(max = 150) String location) {
    }

    // DTOs auxiliares
    public static class ShippingQuoteRequest {
        @NotBlank
        private String zipCode;

        public String getZipCode() {
            return zipCode;
        }

        public void setZipCode(String zipCode) {
            this.zipCode = zipCode;
        }
    }

    public static class CheckoutRequest {
        private String zipCode;
        private String street;
        private String number;
        private String complement;
        private String neighborhood;
        private String city;
        private String state;
        private UUID shippingOptionId;
        private String couponCode;
        private UUID addressId;

        public String getZipCode() {
            return zipCode;
        }

        public void setZipCode(String zipCode) {
            this.zipCode = zipCode;
        }

        public String getStreet() {
            return street;
        }

        public void setStreet(String street) {
            this.street = street;
        }

        public String getNumber() {
            return number;
        }

        public void setNumber(String number) {
            this.number = number;
        }

        public String getComplement() {
            return complement;
        }

        public void setComplement(String complement) {
            this.complement = complement;
        }

        public String getNeighborhood() {
            return neighborhood;
        }

        public void setNeighborhood(String neighborhood) {
            this.neighborhood = neighborhood;
        }

        public String getCity() {
            return city;
        }

        public void setCity(String city) {
            this.city = city;
        }

        public String getState() {
            return state;
        }

        public void setState(String state) {
            this.state = state;
        }

        public UUID getShippingOptionId() {
            return shippingOptionId;
        }

        public void setShippingOptionId(UUID shippingOptionId) {
            this.shippingOptionId = shippingOptionId;
        }

        public String getCouponCode() {
            return couponCode;
        }

        public void setCouponCode(String couponCode) {
            this.couponCode = couponCode;
        }

        public UUID getAddressId() {
            return addressId;
        }

        public void setAddressId(UUID addressId) {
            this.addressId = addressId;
        }
    }

}
