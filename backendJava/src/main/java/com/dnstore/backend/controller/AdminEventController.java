package com.dnstore.backend.controller;

import com.dnstore.backend.dto.EventCalendarDtos.AdminCalendarView;
import com.dnstore.backend.dto.EventCalendarDtos.AdminEventView;
import com.dnstore.backend.dto.EventCalendarDtos.EventUpsertRequest;
import com.dnstore.backend.service.EventCalendarService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;

/** Calendário anual de etapas (ADMIN). A rota já exige ADMIN em {@code SecurityConfiguration}. */
@Slf4j
@RestController
@RequestMapping("/api/admin/events")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminEventController {

    private final EventCalendarService calendarService;

    @GetMapping
    public ResponseEntity<AdminCalendarView> list(@RequestParam(required = false) Integer year) {
        return ResponseEntity.ok(calendarService.adminList(year));
    }

    @PostMapping
    public ResponseEntity<AdminEventView> create(@Valid @RequestBody EventUpsertRequest request) {
        AdminEventView created = calendarService.create(request);
        log.info("event.calendar.created id={} date={}", created.id(), created.date());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<AdminEventView> update(@PathVariable UUID id,
            @Valid @RequestBody EventUpsertRequest request) {
        AdminEventView updated = calendarService.update(id, request);
        log.info("event.calendar.updated id={}", id);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        calendarService.delete(id);
        log.info("event.calendar.deleted id={}", id);
        return ResponseEntity.noContent().build();
    }
}
