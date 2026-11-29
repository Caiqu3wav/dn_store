package com.dnstore.backend.service;

import com.dnstore.backend.dto.EventCalendarDtos.AdminCalendarView;
import com.dnstore.backend.dto.EventCalendarDtos.AdminEventView;
import com.dnstore.backend.dto.EventCalendarDtos.CalendarView;
import com.dnstore.backend.dto.EventCalendarDtos.EventUpsertRequest;
import com.dnstore.backend.dto.EventCalendarDtos.EventView;
import com.dnstore.backend.exception.ResourceNotFoundException;
import com.dnstore.backend.model.Event;
import com.dnstore.backend.model.enums.EventStatus;
import com.dnstore.backend.repository.EventRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Calendário anual de etapas: leitura pública com status calculado e CRUD administrativo. */
@Service
public class EventCalendarService {

    /** Fuso que define "hoje" para o status das etapas, independente do fuso do servidor. */
    public static final ZoneId BUSINESS_ZONE = ZoneId.of("America/Sao_Paulo");

    static final int MIN_YEAR = 2000;
    static final int MAX_YEAR = 2100;

    private final EventRepository eventRepository;
    private final Clock clock;

    @Autowired
    public EventCalendarService(EventRepository eventRepository) {
        this(eventRepository, Clock.system(BUSINESS_ZONE));
    }

    EventCalendarService(EventRepository eventRepository, Clock clock) {
        this.eventRepository = eventRepository;
        this.clock = clock;
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    // ---- Público ----

    /** Etapas publicadas do ano. Sem {@code year}, escolhe o ano da próxima etapa (ou o mais relevante). */
    @Transactional(readOnly = true)
    public CalendarView calendar(Integer year) {
        validateYear(year);
        LocalDate today = today();
        List<Event> published = eventRepository.findByActiveTrueAndPublishedTrueAndDateIsNotNull();
        Event next = EventStatusCalculator.next(published, today).orElse(null);
        List<Integer> years = yearsOf(published);
        int resolved = year != null ? year : defaultYear(years, next, today);
        List<EventView> events = published.stream()
                .filter(e -> e.getDate().getYear() == resolved)
                .sorted(EventStatusCalculator.CALENDAR_ORDER)
                .map(e -> EventView.of(e, EventStatusCalculator.statusOf(e, today, next)))
                .toList();
        return new CalendarView(resolved, years, events);
    }

    @Transactional(readOnly = true)
    public Optional<EventView> nextEvent() {
        List<Event> published = eventRepository.findByActiveTrueAndPublishedTrueAndDateIsNotNull();
        return EventStatusCalculator.next(published, today()).map(e -> EventView.of(e, EventStatus.NEXT));
    }

    private static int defaultYear(List<Integer> years, Event next, LocalDate today) {
        if (next != null) {
            return next.getDate().getYear();
        }
        if (years.contains(today.getYear()) || years.isEmpty()) {
            return today.getYear();
        }
        return years.get(years.size() - 1);
    }

    private static List<Integer> yearsOf(List<Event> events) {
        return events.stream().filter(e -> e.getDate() != null).map(e -> e.getDate().getYear())
                .distinct().sorted().toList();
    }

    // ---- Admin ----

    @Transactional(readOnly = true)
    public AdminCalendarView adminList(Integer year) {
        validateYear(year);
        LocalDate today = today();
        List<Event> all = eventRepository.findByActiveTrue();
        Event next = EventStatusCalculator.next(all.stream().filter(Event::isPublished).toList(), today).orElse(null);
        List<AdminEventView> events = all.stream()
                .filter(e -> year == null || (e.getDate() != null && e.getDate().getYear() == year))
                .sorted(EventStatusCalculator.CALENDAR_ORDER)
                .map(e -> AdminEventView.of(e, adminStatus(e, today, next)))
                .toList();
        return new AdminCalendarView(yearsOf(all), events);
    }

    @Transactional
    public AdminEventView create(EventUpsertRequest request) {
        Event saved = eventRepository.save(apply(new Event(), request));
        return toAdminView(saved);
    }

    @Transactional
    public AdminEventView update(UUID id, EventUpsertRequest request) {
        Event event = eventRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Evento não encontrado."));
        return toAdminView(eventRepository.save(apply(event, request)));
    }

    @Transactional
    public void delete(UUID id) {
        Event event = eventRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Evento não encontrado."));
        eventRepository.delete(event);
    }

    private AdminEventView toAdminView(Event saved) {
        LocalDate today = today();
        Event next = EventStatusCalculator.next(
                eventRepository.findByActiveTrueAndPublishedTrueAndDateIsNotNull(), today).orElse(null);
        return AdminEventView.of(saved, adminStatus(saved, today, next));
    }

    /** Rascunho nunca é "próxima etapa": só concorre ao destaque quem está publicado. */
    private static EventStatus adminStatus(Event e, LocalDate today, Event next) {
        EventStatus status = EventStatusCalculator.statusOf(e, today, next);
        return status == EventStatus.NEXT && !e.isPublished() ? EventStatus.UPCOMING : status;
    }

    private Event apply(Event event, EventUpsertRequest r) {
        if (r.date().getYear() < MIN_YEAR || r.date().getYear() > MAX_YEAR) {
            throw new IllegalArgumentException("Data fora do intervalo permitido (" + MIN_YEAR + "–" + MAX_YEAR + ").");
        }
        event.setName(r.name().trim());
        event.setDate(r.date());
        event.setStageNumber(r.stageNumber());
        event.setDescription(blankToNull(r.description()));
        event.setLocation(blankToNull(r.location()));
        event.setMapUrl(blankToNull(r.mapUrl()));
        event.setMapEmbedUrl(blankToNull(r.mapEmbedUrl()));
        event.setImageUrl(blankToNull(r.imageUrl()));
        event.setRegistrationUrl(blankToNull(r.registrationUrl()));
        event.setCoverageUrl(blankToNull(r.coverageUrl()));
        event.setPublished(Boolean.TRUE.equals(r.published()));
        return event;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static void validateYear(Integer year) {
        if (year != null && (year < MIN_YEAR || year > MAX_YEAR)) {
            throw new IllegalArgumentException("Ano fora do intervalo permitido.");
        }
    }
}
