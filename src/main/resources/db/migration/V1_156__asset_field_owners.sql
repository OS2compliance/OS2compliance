CREATE TABLE asset_field_owners (
    id BIGINT NOT NULL AUTO_INCREMENT,
    asset_id BIGINT NOT NULL,
    field VARCHAR(64) NOT NULL,
    api_client_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_asset_field_owners_field UNIQUE (asset_id, field),
    CONSTRAINT fk_asset_field_owners_asset FOREIGN KEY (asset_id) REFERENCES assets (id) ON DELETE CASCADE,
    -- Slettes nøglen, kan felterne rettes igen
    CONSTRAINT fk_asset_field_owners_api_client FOREIGN KEY (api_client_id) REFERENCES api_clients (id) ON DELETE CASCADE
) COLLATE = utf8mb4_danish_ci;
