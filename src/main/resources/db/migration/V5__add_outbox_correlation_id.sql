-- Korelasyon kimligi outbox kaydiyla birlikte tasinir; relay onu Kafka header'ina koyar,
-- consumer MDC'ye alir. Boylece bir HTTP istegiyle onun tetikledigi asenkron isler
-- (ES projeksiyonu, bildirim) AYNI kimlik altinda loglanir.
ALTER TABLE outbox_event ADD COLUMN correlation_id VARCHAR(64);
