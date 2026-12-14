CREATE TABLE dbs_oversight_compliance_types (
    dbs_oversight_id BIGINT NOT NULL,
    name VARCHAR(255) NOT NULL,
    PRIMARY KEY (dbs_oversight_id, name),
    -- CASCADE som dbs_oversight_assets: rækken må ikke blokere kaskaden fra dbs_supplier
    CONSTRAINT fk_dbs_oversight_compliance_types_oversight FOREIGN KEY (dbs_oversight_id) REFERENCES dbs_oversight(id) ON DELETE CASCADE
);

-- Nulstiller vandmærket, så næste synk henter audits fra backfillFrom igen og giver dem kategori
DELETE FROM settings WHERE setting_key = 'dbs_platform_last_sync';
