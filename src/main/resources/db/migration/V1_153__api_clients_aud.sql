CREATE TABLE api_clients_aud
(
    id                     BIGINT NOT NULL,
    rev                    INT    NOT NULL,
    revtype                TINYINT,
    name                   VARCHAR(255),
    application_identifier VARCHAR(255),
    read_only              BIT,
    on_behalf_of           BIT,
    PRIMARY KEY (id, rev),
    CONSTRAINT fk_api_clients_aud_rev FOREIGN KEY (rev) REFERENCES revinfo (rev)
);
