package com.dnstore.backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.dnstore.backend.dto.EventCalendarDtos.AdminEventView;
import com.dnstore.backend.dto.EventCalendarDtos.EventUpsertRequest;
import com.dnstore.backend.dto.EventCalendarDtos.EventView;
import jakarta.persistence.EntityManagerFactory;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Aplica todas as migrations (incluindo a V31) num MySQL 8 descartável em 127.0.0.1:33316 e deixa o Hibernate
 * validar o mapeamento de {@code Event} contra o schema real ({@code ddl-auto=validate} sobe junto com o contexto).
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        args = {
                "--spring.config.location=classpath:/application-integration-local.properties",
                "--spring.datasource.password=dn_store_it_test_password"
        })
@ActiveProfiles("integration-local")
class EventCalendarSchemaMySqlIT {

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private Flyway flyway;
    @Autowired
    private EntityManagerFactory entityManagerFactory;
    @Autowired
    private EventCalendarService calendarService;

    @Test
    void migrationV31IsAppliedAndHibernateValidatesTheEventsTable() {
        flyway.validate();
        assertThat(flyway.info().pending()).isEmpty();
        assertThat(flyway.info().applied())
                .anySatisfy(info -> assertThat(info.getVersion().getVersion()).isEqualTo("31"));
        assertThat(entityManagerFactory.isOpen()).isTrue();

        Map<String, String> columns = new java.util.HashMap<>();
        jdbc.query("SELECT column_name, column_type, is_nullable, column_default FROM information_schema.columns "
                        + "WHERE table_schema = DATABASE() AND table_name = 'events'",
                rs -> {
                    columns.put(rs.getString("column_name"),
                            rs.getString("column_type") + "/" + rs.getString("is_nullable") + "/"
                                    + rs.getString("column_default"));
                });
        assertThat(columns)
                .containsEntry("stage_number", "int/YES/null")
                .containsEntry("coverage_url", "varchar(500)/YES/null")
                .containsEntry("map_embed_url", "varchar(1000)/YES/null")
                .containsEntry("published", "tinyint(1)/NO/0");
    }

    @Test
    void eventsTableAndTextColumnsAreUtf8mb4() {
        String collation = jdbc.queryForObject("SELECT table_collation FROM information_schema.tables "
                + "WHERE table_schema = DATABASE() AND table_name = 'events'", String.class);
        assertThat(collation).startsWith("utf8mb4");

        List<String> charsets = jdbc.queryForList("SELECT DISTINCT character_set_name FROM information_schema.columns "
                + "WHERE table_schema = DATABASE() AND table_name = 'events' AND character_set_name IS NOT NULL",
                String.class);
        assertThat(charsets).containsExactly("utf8mb4");
    }

    @Test
    void seedHasTheFour2026StagesWithAccentsIntact() {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT name, event_date, location, map_url, map_embed_url, registration_url, stage_number, "
                        + "published, active, `date` AS legacy_date FROM events "
                        + "WHERE name LIKE '%Etapa - %' AND event_date BETWEEN '2026-01-01' AND '2026-12-31' "
                        + "ORDER BY event_date");

        assertThat(rows).extracting(r -> r.get("name")).containsExactly(
                "1ª Etapa - Roseira", "2ª Etapa - Lagoinha", "3ª Etapa - Lorena", "4ª Etapa - Passa Quatro");
        assertThat(rows).extracting(r -> r.get("event_date").toString())
                .containsExactly("2026-02-22", "2026-04-26", "2026-07-26", "2026-11-22");
        assertThat(rows).extracting(r -> r.get("stage_number")).containsExactly(1, 2, 3, 4);
        assertThat(rows).allSatisfy(r -> {
            assertThat(r.get("published")).isIn(true, 1);
            assertThat(r.get("active")).isIn(true, 1);
            assertThat(r.get("legacy_date")).isNull();
        });
        assertThat(rows.get(0).get("map_url")).isNull();
        assertThat(rows.get(1).get("map_url")).isNull();
        assertThat(rows.get(2).get("map_url")).isEqualTo("https://maps.app.goo.gl/PBagJ4RLe8K4WRH97");
        assertThat(rows.get(3).get("location")).isEqualTo("Praça Jardim dos Leões, Centro, Passa Quatro - MG");
        assertThat((String) rows.get(3).get("map_embed_url")).startsWith("https://www.google.com/maps/embed?pb=");
        assertThat(rows.get(3).get("registration_url")).isEqualTo("https://desafionatureza.com.br");
    }

    @Test
    void legacyInsertWithoutPublishedStaysHiddenFromTheCalendar() {
        String id = java.util.UUID.randomUUID().toString();
        jdbc.update("INSERT INTO events (id, name, event_date) VALUES (?, ?, ?)", id, "it-legado", "2030-01-01");
        try {
            assertThat(jdbc.queryForObject("SELECT published FROM events WHERE id = ?", Boolean.class, id)).isFalse();
            assertThat(calendarService.calendar(2030).events()).isEmpty();
            assertThat(calendarService.adminList(2030).events())
                    .extracting(AdminEventView::name).contains("it-legado");
        } finally {
            jdbc.update("DELETE FROM events WHERE id = ?", id);
        }
    }

    @Test
    void publicCalendarReadsTheSeedAndAdminCrudRoundTripsOnMysql() {
        assertThat(calendarService.calendar(2026).events())
                .extracting(EventView::name)
                .containsSubsequence("1ª Etapa - Roseira", "2ª Etapa - Lagoinha", "3ª Etapa - Lorena",
                        "4ª Etapa - Passa Quatro");

        EventUpsertRequest create = new EventUpsertRequest("it-5ª Etapa – São José", LocalDate.parse("2099-03-07"),
                5, "", "", "", "", "", "", "https://example.com/fotos", true);
        AdminEventView created = calendarService.create(create);
        try {
            assertThat(created.published()).isTrue();
            assertThat(created.location()).isNull();
            assertThat(calendarService.calendar(2099).events())
                    .singleElement().satisfies(e -> {
                        assertThat(e.name()).isEqualTo("it-5ª Etapa – São José");
                        assertThat(e.coverageUrl()).isEqualTo("https://example.com/fotos");
                    });

            calendarService.update(created.id(), new EventUpsertRequest("it-5ª Etapa – São José", LocalDate.parse("2099-03-07"),
                    5, null, "Local novo", null, null, null, null, null, false));
            assertThat(calendarService.calendar(2099).events()).isEmpty();
            assertThat(calendarService.adminList(2099).events())
                    .singleElement().extracting(AdminEventView::location).isEqualTo("Local novo");
        } finally {
            calendarService.delete(created.id());
        }
        assertThat(calendarService.adminList(2099).events()).isEmpty();
    }
}
