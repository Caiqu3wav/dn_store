-- Campos de rastreamento no pedido e tabela de eventos da linha do tempo do cliente.
-- Migration aditiva; não altera nem remove dados existentes.

ALTER TABLE orders
    ADD COLUMN tracking_code VARCHAR(100) NULL,
    ADD COLUMN carrier_name VARCHAR(100) NULL,
    ADD COLUMN tracking_url VARCHAR(500) NULL,
    ADD COLUMN tracking_updated_at DATETIME NULL,
    ADD COLUMN shipped_at DATETIME NULL,
    ADD COLUMN delivered_at DATETIME NULL;

CREATE TABLE IF NOT EXISTS order_tracking_events (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    order_id VARCHAR(36) NOT NULL,
    status VARCHAR(50) NOT NULL,
    title VARCHAR(150) NOT NULL,
    description VARCHAR(500) NULL,
    location VARCHAR(150) NULL,
    occurred_at DATETIME NOT NULL,
    created_by VARCHAR(150) NULL,
    CONSTRAINT fk_order_tracking_events_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
    INDEX idx_order_tracking_events_order_time (order_id, occurred_at)
);
