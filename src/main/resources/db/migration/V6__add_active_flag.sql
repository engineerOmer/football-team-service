-- Soft delete: görünür `active` bayrağı (Model B).
-- Satır silinmez, pasife çekilir; sorgularda elle filtrelenir, reaktivasyon mümkün.
-- ddl-auto=validate kullanıldığı için kolon tipi entity ile birebir uyuşmalı: BOOLEAN NOT NULL.
-- Mevcut satırların hepsi aktif kabul edilir (DEFAULT TRUE).

ALTER TABLE club   ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE team   ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE player ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;

-- Aktif oyuncu listeleme/arama sık kullanıldığı için kısmi index (yalnızca aktifleri kapsar).
CREATE INDEX idx_player_team_active ON player (team_id) WHERE active;
