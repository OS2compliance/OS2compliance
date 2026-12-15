ALTER TABLE api_clients
    ADD COLUMN blocked BIT NOT NULL DEFAULT b'0',
    ADD COLUMN icon MEDIUMBLOB NULL,
    ADD COLUMN icon_version INT NULL;

ALTER TABLE api_clients_aud ADD COLUMN blocked BIT;
