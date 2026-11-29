package com.dnstore.backend.dto;

import com.dnstore.backend.model.Event;
import com.dnstore.backend.model.enums.EventStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** DTOs do calendário de eventos. O status é sempre calculado pela data e nunca persistido. */
public final class EventCalendarDtos {

    private EventCalendarDtos() {
    }

    /** Aceita vazio (campo opcional não preenchido) ou uma URL http(s); bloqueia javascript:, data: etc. */
    static final String HTTP_URL = "^(https?://\\S+)?$";
    /** O mapa vira {@code src} de um iframe, então só aceitamos o embed oficial do Google Maps. */
    static final String MAPS_EMBED_URL = "^(https://www\\.google\\.com/maps/embed\\?\\S+)?$";
    static final String URL_MESSAGE = "Informe uma URL válida iniciando com http:// ou https://.";

    public record EventUpsertRequest(
            @NotBlank(message = "Informe o título.") @Size(max = 150, message = "Máximo de 150 caracteres.")
            String name,
            @NotNull(message = "Informe a data.") LocalDate date,
            @Min(value = 1, message = "Mínimo 1.") @Max(value = 99, message = "Máximo 99.") Integer stageNumber,
            @Size(max = 5000, message = "Máximo de 5000 caracteres.") String description,
            @Size(max = 150, message = "Máximo de 150 caracteres.") String location,
            @Size(max = 500, message = "Máximo de 500 caracteres.") @Pattern(regexp = HTTP_URL, message = URL_MESSAGE)
            String mapUrl,
            @Size(max = 1000, message = "Máximo de 1000 caracteres.")
            @Pattern(regexp = MAPS_EMBED_URL, message = "Use o link de incorporação do Google Maps (https://www.google.com/maps/embed?...).")
            String mapEmbedUrl,
            @Size(max = 500, message = "Máximo de 500 caracteres.") @Pattern(regexp = HTTP_URL, message = URL_MESSAGE)
            String imageUrl,
            @Size(max = 500, message = "Máximo de 500 caracteres.") @Pattern(regexp = HTTP_URL, message = URL_MESSAGE)
            String registrationUrl,
            @Size(max = 500, message = "Máximo de 500 caracteres.") @Pattern(regexp = HTTP_URL, message = URL_MESSAGE)
            String coverageUrl,
            Boolean published) {
    }

    /** Etapa como o site público a enxerga. */
    public record EventView(UUID id, String name, Integer stageNumber, LocalDate date, String description,
            String location, String mapUrl, String mapEmbedUrl, String imageUrl, String registrationUrl,
            String coverageUrl, EventStatus status) {

        public static EventView of(Event e, EventStatus status) {
            return new EventView(e.getId(), e.getName(), e.getStageNumber(), e.getDate(), e.getDescription(),
                    e.getLocation(), e.getMapUrl(), e.getMapEmbedUrl(), e.getImageUrl(), e.getRegistrationUrl(),
                    e.getCoverageUrl(), status);
        }
    }

    /** Resposta pública: ano exibido, anos com etapas publicadas e as etapas do ano. */
    public record CalendarView(int year, List<Integer> availableYears, List<EventView> events) {
    }

    /** Etapa como o admin a enxerga (inclui rascunhos). */
    public record AdminEventView(UUID id, String name, Integer stageNumber, LocalDate date, String description,
            String location, String mapUrl, String mapEmbedUrl, String imageUrl, String registrationUrl,
            String coverageUrl, boolean published, EventStatus status) {

        public static AdminEventView of(Event e, EventStatus status) {
            return new AdminEventView(e.getId(), e.getName(), e.getStageNumber(), e.getDate(), e.getDescription(),
                    e.getLocation(), e.getMapUrl(), e.getMapEmbedUrl(), e.getImageUrl(), e.getRegistrationUrl(),
                    e.getCoverageUrl(), e.isPublished(), status);
        }
    }

    public record AdminCalendarView(List<Integer> availableYears, List<AdminEventView> events) {
    }
}
