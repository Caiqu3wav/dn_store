package com.dnstore.backend.repository;

import com.dnstore.backend.model.Order;
import com.dnstore.backend.model.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface OrderRepository extends JpaRepository<Order, UUID> {

    @Override
    @EntityGraph(attributePaths = "user")
    List<Order> findAll();

    /** Pedidos mais recentes primeiro (desempate por id). Com Pageable o LIMIT é aplicado no SQL. */
    @EntityGraph(attributePaths = "user")
    List<Order> findAllByOrderByCreatedAtDescIdAsc(Pageable pageable);

    /** Igual a {@link #findAllByOrderByCreatedAtDescIdAsc}, sem os pedidos nos status informados. */
    @EntityGraph(attributePaths = "user")
    List<Order> findByStatusNotInOrderByCreatedAtDescIdAsc(Collection<String> statuses, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.id = :orderId")
    java.util.Optional<Order> findByIdForUpdate(@Param("orderId") UUID orderId);

    @Query("SELECT o FROM Order o JOIN FETCH o.user JOIN FETCH o.address WHERE o.id = :orderId")
    java.util.Optional<Order> findByIdWithUser(@Param("orderId") UUID orderId);

    List<Order> findByUser(User user);

    List<Order> findByUserId(UUID userId);

    @EntityGraph(attributePaths = { "items", "items.productVariant", "items.productVariant.product", "coupon" })
    List<Order> findByUserIdOrderByCreatedAtDescIdAsc(UUID userId);

    @EntityGraph(attributePaths = { "items", "items.productVariant", "items.productVariant.product", "address",
            "coupon" })
    java.util.Optional<Order> findByIdAndUser_Id(UUID id, UUID userId);

    List<Order> findByStatus(String status);

    @Query("SELECT o.id FROM Order o WHERE o.status IN :statuses AND o.createdAt <= :createdBefore")
    List<UUID> findIdsByStatusInAndCreatedAtBefore(
            @Param("statuses") List<String> statuses,
            @Param("createdBefore") LocalDateTime createdBefore);

    @Query("SELECT COALESCE(SUM(o.total), 0) FROM Order o WHERE o.status IN :statuses")
    BigDecimal sumTotalByStatusIn(@Param("statuses") java.util.Collection<String> statuses);

    long countByStatusIn(java.util.Collection<String> statuses);
}
