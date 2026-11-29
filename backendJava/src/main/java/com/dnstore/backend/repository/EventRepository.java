package com.dnstore.backend.repository;

import com.dnstore.backend.model.Event;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface EventRepository extends JpaRepository<Event, UUID> {
    /** Eventos visíveis no site público (ativos e publicados), ordenados por data. */
    List<Event> findByActiveTrueAndPublishedTrueOrderByDateAsc();

    /** Base do calendário público: ativos, publicados e com data definida. */
    List<Event> findByActiveTrueAndPublishedTrueAndDateIsNotNull();

    /** Base do calendário administrativo: tudo que não foi removido pelo fluxo antigo (active=false). */
    List<Event> findByActiveTrue();
}
