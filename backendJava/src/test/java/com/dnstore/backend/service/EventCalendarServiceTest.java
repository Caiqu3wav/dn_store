package com.dnstore.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.dnstore.backend.dto.EventCalendarDtos.AdminEventView;
import com.dnstore.backend.dto.EventCalendarDtos.CalendarView;
import com.dnstore.backend.dto.EventCalendarDtos.EventUpsertRequest;
import com.dnstore.backend.dto.EventCalendarDtos.EventView;
import com.dnstore.backend.exception.ResourceNotFoundException;
import com.dnstore.backend.model.Event;
import com.dnstore.backend.model.enums.EventStatus;
import com.dnstore.backend.repository.EventRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EventCalendarServiceTest {

    private final EventRepository repository = mock(EventRepository.class);

    private EventCalendarService serviceAt(String instant) {
        return new EventCalendarService(repository,
                Clock.fixed(Instant.parse(instant), EventCalendarService.BUSINESS_ZONE));
    }

    private static Event event(String name, String date, boolean published) {
        Event e = new Event();
        e.setId(UUID.randomUUID());
        e.setName(name);
        e.setDate(LocalDate.parse(date));
        e.setPublished(published);
        return e;
    }

    private void givenPublished(Event... events) {
        when(repository.findByActiveTrueAndPublishedTrueAndDateIsNotNull()).thenReturn(List.of(events));
    }

    private static EventStatus statusOf(CalendarView view, String name) {
        return view.events().stream().filter(e -> e.name().equals(name)).findFirst().orElseThrow().status();
    }

    @Test
    void pastEventsAreCompletedNearestFutureIsNextOthersUpcoming() {
        Event past = event("passada", "2026-11-22", true);
        Event soon = event("proxima", "2027-03-07", true);
        Event later = event("depois", "2027-05-02", true);
        givenPublished(past, later, soon);

        CalendarView y2027 = serviceAt("2026-11-29T15:00:00Z").calendar(2027);

        assertThat(statusOf(y2027, "proxima")).isEqualTo(EventStatus.NEXT);
        assertThat(statusOf(y2027, "depois")).isEqualTo(EventStatus.UPCOMING);
        assertThat(serviceAt("2026-11-29T15:00:00Z").calendar(2026).events())
                .singleElement().extracting(EventView::status).isEqualTo(EventStatus.COMPLETED);
        assertThat(y2027.events()).extracting(EventView::name).containsExactly("proxima", "depois");
        assertThat(y2027.availableYears()).containsExactly(2026, 2027);
    }

    @Test
    void eventDayIsStillNextAndTheDayAfterItIsCompleted() {
        Event e = event("dia", "2026-11-22", true);
        givenPublished(e);

        // 22/11 às 12:00 em São Paulo (15:00Z): é o próprio dia → ainda é a próxima etapa.
        assertThat(statusOf(serviceAt("2026-11-22T15:00:00Z").calendar(2026), "dia")).isEqualTo(EventStatus.NEXT);
        // 22/11 às 23:59 em São Paulo (02:59Z do dia 23): continua o dia do evento.
        assertThat(statusOf(serviceAt("2026-11-23T02:59:00Z").calendar(2026), "dia")).isEqualTo(EventStatus.NEXT);
        // 23/11 às 00:00 em São Paulo (03:00Z): passou.
        assertThat(statusOf(serviceAt("2026-11-23T03:00:00Z").calendar(2026), "dia")).isEqualTo(EventStatus.COMPLETED);
    }

    @Test
    void timeZoneDecidesTodayNotUtc() {
        Event e = event("ano", "2026-12-31", true);
        givenPublished(e);

        // 01/01/2027 01:00Z ainda é 31/12/2026 22:00 em São Paulo: evento do dia 31 segue como próxima etapa.
        assertThat(statusOf(serviceAt("2027-01-01T01:00:00Z").calendar(2026), "ano")).isEqualTo(EventStatus.NEXT);
        // 01/01/2027 03:00Z é 00:00 em São Paulo: virou o ano, o evento passou.
        assertThat(statusOf(serviceAt("2027-01-01T03:00:00Z").calendar(2026), "ano")).isEqualTo(EventStatus.COMPLETED);
    }

    @Test
    void yearTurnPromotesFirstEventOfNewYearToNext() {
        Event dec = event("dezembro", "2026-12-20", true);
        Event jan = event("janeiro", "2027-01-10", true);
        givenPublished(dec, jan);

        CalendarView onNewYear = serviceAt("2027-01-01T12:00:00Z").calendar(null);

        assertThat(onNewYear.year()).isEqualTo(2027);
        assertThat(onNewYear.events()).singleElement().extracting(EventView::status).isEqualTo(EventStatus.NEXT);
        assertThat(serviceAt("2027-01-01T12:00:00Z").calendar(2026).events())
                .singleElement().extracting(EventView::status).isEqualTo(EventStatus.COMPLETED);
    }

    @Test
    void sameDateTieBreaksByStageNumberAndOnlyOneIsNext() {
        Event second = event("B", "2027-02-01", true);
        second.setStageNumber(2);
        Event first = event("A", "2027-02-01", true);
        first.setStageNumber(1);
        givenPublished(second, first);

        CalendarView view = serviceAt("2027-01-01T12:00:00Z").calendar(2027);

        assertThat(statusOf(view, "A")).isEqualTo(EventStatus.NEXT);
        assertThat(statusOf(view, "B")).isEqualTo(EventStatus.UPCOMING);
    }

    @Test
    void defaultYearFallsBackToCurrentThenLatestWhenNothingIsUpcoming() {
        givenPublished(event("a", "2026-02-22", true));
        assertThat(serviceAt("2026-11-29T15:00:00Z").calendar(null).year()).isEqualTo(2026);

        givenPublished(event("a", "2025-02-22", true));
        assertThat(serviceAt("2026-11-29T15:00:00Z").calendar(null).year()).isEqualTo(2025);

        givenPublished();
        CalendarView empty = serviceAt("2026-11-29T15:00:00Z").calendar(null);
        assertThat(empty.year()).isEqualTo(2026);
        assertThat(empty.events()).isEmpty();
        assertThat(empty.availableYears()).isEmpty();
    }

    @Test
    void nextEventIsEmptyWhenEverythingIsInThePast() {
        givenPublished(event("a", "2026-11-22", true));
        assertThat(serviceAt("2026-11-29T15:00:00Z").nextEvent()).isEmpty();

        givenPublished(event("a", "2026-11-22", true), event("b", "2027-04-04", true));
        assertThat(serviceAt("2026-11-29T15:00:00Z").nextEvent()).map(EventView::name).contains("b");
    }

    @Test
    void rejectsYearOutsideSupportedRange() {
        assertThatThrownBy(() -> serviceAt("2026-11-29T15:00:00Z").calendar(1999))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> serviceAt("2026-11-29T15:00:00Z").adminList(2101))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void adminListShowsDraftsButNeverMarksThemAsNext() {
        Event draft = event("rascunho", "2027-01-10", false);
        Event published = event("publicada", "2027-02-10", true);
        when(repository.findByActiveTrue()).thenReturn(List.of(published, draft));

        var view = serviceAt("2026-11-29T15:00:00Z").adminList(2027);

        assertThat(view.events()).extracting(AdminEventView::name).containsExactly("rascunho", "publicada");
        assertThat(view.events()).extracting(AdminEventView::status)
                .containsExactly(EventStatus.UPCOMING, EventStatus.NEXT);
    }

    @Test
    void createTrimsAndNormalizesBlankOptionalFieldsToNull() {
        when(repository.save(any(Event.class))).thenAnswer(inv -> {
            Event e = inv.getArgument(0);
            e.setId(UUID.randomUUID());
            return e;
        });
        EventUpsertRequest request = new EventUpsertRequest("  5ª Etapa  ", LocalDate.parse("2027-03-07"), 5,
                "  ", "", "", "", "", "", "", null);

        AdminEventView created = serviceAt("2026-11-29T15:00:00Z").create(request);

        assertThat(created.name()).isEqualTo("5ª Etapa");
        assertThat(created.location()).isNull();
        assertThat(created.description()).isNull();
        assertThat(created.registrationUrl()).isNull();
        assertThat(created.published()).isFalse();
    }

    @Test
    void createRejectsDateOutsideSupportedRange() {
        EventUpsertRequest request = new EventUpsertRequest("x", LocalDate.parse("1990-01-01"), null,
                null, null, null, null, null, null, null, true);
        assertThatThrownBy(() -> serviceAt("2026-11-29T15:00:00Z").create(request))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void updateAndDeleteOfUnknownIdThrowNotFound() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());
        EventUpsertRequest request = new EventUpsertRequest("x", LocalDate.parse("2027-01-01"), null,
                null, null, null, null, null, null, null, true);

        assertThatThrownBy(() -> serviceAt("2026-11-29T15:00:00Z").update(id, request))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> serviceAt("2026-11-29T15:00:00Z").delete(id))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteRemovesTheRow() {
        Event e = event("x", "2027-01-01", true);
        when(repository.findById(e.getId())).thenReturn(Optional.of(e));
        serviceAt("2026-11-29T15:00:00Z").delete(e.getId());
        verify(repository).delete(e);
    }
}
