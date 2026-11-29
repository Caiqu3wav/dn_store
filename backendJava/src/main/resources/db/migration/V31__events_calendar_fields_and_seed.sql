-- Calendário anual: campos novos em events (somente aditivo) e seed das 4 etapas de 2026.

SET @migration_sql = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'events'
       AND column_name = 'stage_number') = 0,
    'ALTER TABLE events ADD COLUMN stage_number INT NULL',
    'SELECT 1'
);
PREPARE migration_statement FROM @migration_sql;
EXECUTE migration_statement;
DEALLOCATE PREPARE migration_statement;

SET @migration_sql = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'events'
       AND column_name = 'coverage_url') = 0,
    'ALTER TABLE events ADD COLUMN coverage_url VARCHAR(500) NULL',
    'SELECT 1'
);
PREPARE migration_statement FROM @migration_sql;
EXECUTE migration_statement;
DEALLOCATE PREPARE migration_statement;

SET @migration_sql = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'events'
       AND column_name = 'map_embed_url') = 0,
    'ALTER TABLE events ADD COLUMN map_embed_url VARCHAR(1000) NULL',
    'SELECT 1'
);
PREPARE migration_statement FROM @migration_sql;
EXECUTE migration_statement;
DEALLOCATE PREPARE migration_statement;

-- DEFAULT FALSE: eventos já existentes (criados pelo admin antigo) não aparecem no site público.
SET @migration_sql = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'events'
       AND column_name = 'published') = 0,
    'ALTER TABLE events ADD COLUMN published BOOLEAN NOT NULL DEFAULT FALSE',
    'SELECT 1'
);
PREPARE migration_statement FROM @migration_sql;
EXECUTE migration_statement;
DEALLOCATE PREPARE migration_statement;

-- Seed: 4 etapas de 2026 (idempotente por nome + data).
INSERT INTO events (id, name, description, event_date, location, map_url, map_embed_url,
                    registration_url, stage_number, active, published)
SELECT UUID(), '1ª Etapa - Roseira',
       'Prepare-se para encarar as trilhas e superar seus limites em Roseira.',
       '2026-02-22', 'Roseira - SP', NULL, NULL, NULL, 1, TRUE, TRUE
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM events WHERE name = '1ª Etapa - Roseira' AND event_date = '2026-02-22');

INSERT INTO events (id, name, description, event_date, location, map_url, map_embed_url,
                    registration_url, stage_number, active, published)
SELECT UUID(), '2ª Etapa - Lagoinha',
       'Lagoinha é o cenário para mais uma jornada de superação.',
       '2026-04-26', 'Lagoinha - SP', NULL, NULL, NULL, 2, TRUE, TRUE
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM events WHERE name = '2ª Etapa - Lagoinha' AND event_date = '2026-04-26');

INSERT INTO events (id, name, description, event_date, location, map_url, map_embed_url,
                    registration_url, stage_number, active, published)
SELECT UUID(), '3ª Etapa - Lorena',
       'A etapa de Lorena vai testar seus limites.',
       '2026-07-26', 'Lorena - SP', 'https://maps.app.goo.gl/PBagJ4RLe8K4WRH97', NULL, NULL, 3, TRUE, TRUE
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM events WHERE name = '3ª Etapa - Lorena' AND event_date = '2026-07-26');

INSERT INTO events (id, name, description, event_date, location, map_url, map_embed_url,
                    registration_url, stage_number, active, published)
SELECT UUID(), '4ª Etapa - Passa Quatro',
       'Passa Quatro nos espera. E você, está pronto para o próximo desafio?',
       '2026-11-22', 'Praça Jardim dos Leões, Centro, Passa Quatro - MG',
       'https://maps.app.goo.gl/3rQrvDW23DKR18iE9',
       'https://www.google.com/maps/embed?pb=!4v1788907472206!6m8!1m7!1szNVlcQNcA-XjUiBCwG6p-Q!2m2!1d-22.38570114984845!2d-44.96615513345214!3f254.80728653522155!4f-5.488411998401389!5f0.7820865974627469',
       'https://desafionatureza.com.br', 4, TRUE, TRUE
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM events WHERE name = '4ª Etapa - Passa Quatro' AND event_date = '2026-11-22');
