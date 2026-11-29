package com.dnstore.backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dnstore.backend.dto.EventCalendarDtos.AdminCalendarView;
import com.dnstore.backend.dto.EventCalendarDtos.AdminEventView;
import com.dnstore.backend.dto.EventCalendarDtos.CalendarView;
import com.dnstore.backend.dto.EventCalendarDtos.EventView;
import com.dnstore.backend.exception.GlobalExceptionHandler;
import com.dnstore.backend.exception.ResourceNotFoundException;
import com.dnstore.backend.model.Event;
import com.dnstore.backend.model.enums.EventStatus;
import com.dnstore.backend.repository.EventRepository;
import com.dnstore.backend.service.EventCalendarService;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** Contrato HTTP do calendário: validação (400 padrão do GlobalExceptionHandler), 201/204/404 e rotas públicas. */
class AdminEventControllerTest {

    private final EventCalendarService service = mock(EventCalendarService.class);
    private final EventRepository repository = mock(EventRepository.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new AdminEventController(service), new EventController(repository, service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private static AdminEventView view(UUID id) {
        return new AdminEventView(id, "5ª Etapa", 5, LocalDate.parse("2027-03-07"), null, null, null, null, null,
                null, null, true, EventStatus.NEXT);
    }

    private ResultActions postJson(String body) throws Exception {
        return mockMvc.perform(post("/api/admin/events").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void createWithOnlyTitleAndDateReturns201() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.create(any())).thenReturn(view(id));

        postJson("{\"name\":\"5ª Etapa\",\"date\":\"2027-03-07\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.status").value("NEXT"));
    }

    @Test
    void createWithoutTitleOrDateReturns400WithFieldErrors() throws Exception {
        postJson("{\"name\":\"  \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed."))
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.date").exists());
        verify(service, never()).create(any());
    }

    @Test
    void createRejectsInvalidDateAndNonHttpUrlsAndTooLongTitle() throws Exception {
        postJson("{\"name\":\"x\",\"date\":\"2027-02-30\"}").andExpect(status().isBadRequest());
        postJson("{\"name\":\"x\",\"date\":\"07/03/2027\"}").andExpect(status().isBadRequest());

        postJson("{\"name\":\"x\",\"date\":\"2027-03-07\",\"registrationUrl\":\"javascript:alert(1)\","
                + "\"coverageUrl\":\"ftp://x\",\"mapUrl\":\"nao-e-url\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.registrationUrl").exists())
                .andExpect(jsonPath("$.errors.coverageUrl").exists())
                .andExpect(jsonPath("$.errors.mapUrl").exists());

        postJson("{\"name\":\"" + "a".repeat(151) + "\",\"date\":\"2027-03-07\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists());
        verify(service, never()).create(any());
    }

    @Test
    void mapEmbedMustBeAGoogleMapsEmbedUrl() throws Exception {
        postJson("{\"name\":\"x\",\"date\":\"2027-03-07\",\"mapEmbedUrl\":\"https://evil.example/maps/embed?x=1\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.mapEmbedUrl").exists());

        when(service.create(any())).thenReturn(view(UUID.randomUUID()));
        postJson("{\"name\":\"x\",\"date\":\"2027-03-07\","
                + "\"mapEmbedUrl\":\"https://www.google.com/maps/embed?pb=!1m2\"}")
                .andExpect(status().isCreated());
    }

    @Test
    void emptyOptionalUrlsAreAccepted() throws Exception {
        when(service.create(any())).thenReturn(view(UUID.randomUUID()));
        postJson("{\"name\":\"x\",\"date\":\"2027-03-07\",\"registrationUrl\":\"\",\"coverageUrl\":\"\","
                + "\"mapUrl\":\"\",\"mapEmbedUrl\":\"\",\"imageUrl\":\"\"}").andExpect(status().isCreated());
    }

    @Test
    void updateAndDeleteOfUnknownIdReturn404() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.update(any(), any())).thenThrow(new ResourceNotFoundException("Evento não encontrado."));
        org.mockito.Mockito.doThrow(new ResourceNotFoundException("Evento não encontrado."))
                .when(service).delete(id);

        mockMvc.perform(put("/api/admin/events/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"x\",\"date\":\"2027-03-07\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/admin/events/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void deleteReturns204() throws Exception {
        mockMvc.perform(delete("/api/admin/events/" + UUID.randomUUID())).andExpect(status().isNoContent());
    }

    @Test
    void invalidYearParamIsABadRequest() throws Exception {
        mockMvc.perform(get("/api/admin/events").param("year", "abc")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/events/calendar").param("year", "abc")).andExpect(status().isBadRequest());
    }

    @Test
    void publicCalendarAndNextEndpoints() throws Exception {
        when(service.calendar(2027)).thenReturn(new CalendarView(2027, List.of(2026, 2027), List.of()));
        when(service.adminList(null)).thenReturn(new AdminCalendarView(List.of(), List.of()));
        when(service.nextEvent()).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/events/calendar").param("year", "2027"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.year").value(2027))
                .andExpect(jsonPath("$.availableYears[1]").value(2027));
        mockMvc.perform(get("/api/events/next")).andExpect(status().isNoContent());

        when(service.nextEvent()).thenReturn(Optional.of(new EventView(UUID.randomUUID(), "n", null,
                LocalDate.parse("2027-03-07"), null, null, null, null, null, null, null, EventStatus.NEXT)));
        mockMvc.perform(get("/api/events/next")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NEXT"));
    }

    @Test
    void publicGetByIdHidesUnpublishedAndInactiveEvents() throws Exception {
        Event draft = new Event();
        draft.setId(UUID.randomUUID());
        draft.setName("rascunho");
        Event live = new Event();
        live.setId(UUID.randomUUID());
        live.setName("publicada");
        live.setPublished(true);
        Event removed = new Event();
        removed.setId(UUID.randomUUID());
        removed.setPublished(true);
        removed.setActive(false);
        when(repository.findById(draft.getId())).thenReturn(Optional.of(draft));
        when(repository.findById(live.getId())).thenReturn(Optional.of(live));
        when(repository.findById(removed.getId())).thenReturn(Optional.of(removed));

        mockMvc.perform(get("/api/events/" + draft.getId())).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/events/" + removed.getId())).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/events/" + live.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("publicada"));
    }
}
