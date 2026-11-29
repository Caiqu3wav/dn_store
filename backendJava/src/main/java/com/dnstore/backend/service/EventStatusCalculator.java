package com.dnstore.backend.service;

import com.dnstore.backend.model.Event;
import com.dnstore.backend.model.enums.EventStatus;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.Optional;

/**
 * Regra de status do calendário. O dia do evento ainda conta como "próxima etapa" (data >= hoje);
 * "hoje" é decidido pelo chamador, no fuso do negócio.
 */
final class EventStatusCalculator {

    /** Ordem estável do calendário: data, número da etapa (sem número por último), nome e id. */
    static final Comparator<Event> CALENDAR_ORDER = Comparator
            .comparing(Event::getDate, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(Event::getStageNumber, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(Event::getName, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(Event::getId, Comparator.nullsLast(Comparator.naturalOrder()));

    private EventStatusCalculator() {
    }

    /** A publicada de data mais próxima a partir de hoje; em empate de data vale {@link #CALENDAR_ORDER}. */
    static Optional<Event> next(Collection<Event> published, LocalDate today) {
        return published.stream()
                .filter(e -> e.getDate() != null && !e.getDate().isBefore(today))
                .min(CALENDAR_ORDER);
    }

    static EventStatus statusOf(Event event, LocalDate today, Event next) {
        if (event.getDate() != null && event.getDate().isBefore(today)) {
            return EventStatus.COMPLETED;
        }
        return isSame(next, event) ? EventStatus.NEXT : EventStatus.UPCOMING;
    }

    private static boolean isSame(Event a, Event b) {
        return a != null && (a == b || (a.getId() != null && a.getId().equals(b.getId())));
    }
}
