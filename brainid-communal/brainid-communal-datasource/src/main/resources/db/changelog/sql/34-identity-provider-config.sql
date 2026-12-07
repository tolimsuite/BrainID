CREATE TABLE IF NOT EXISTS brainid_identity_provider_config
(
    id                 varchar(45)   NOT NULL,
    instid             varchar(45)   NOT NULL,
    type               varchar(16)   NOT NULL,
    endpoint           varchar(1024) NOT NULL,
    api_key_ciphertext varchar(1024) DEFAULT NULL,
    timeout_seconds    integer       NOT NULL DEFAULT 5,
    status             smallint      NOT NULL DEFAULT 1,
    createdby          varchar(64)   DEFAULT NULL,
    createddate        timestamp     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modifiedby         varchar(64)   DEFAULT NULL,
    modifieddate       timestamp     DEFAULT NULL,
    PRIMARY KEY (id)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_identity_provider_config_instid_type
    ON brainid_identity_provider_config (instid, type);