CREATE TABLE IF NOT EXISTS brainid_signing_keys
(
    id                    varchar(45)  NOT NULL,
    instid                varchar(45)  NOT NULL,
    name                  varchar(100) NOT NULL,
    purpose               varchar(16)  NOT NULL,
    algorithm             varchar(16)  NOT NULL,
    publickey             text         NOT NULL,
    privatekey_ciphertext text         NOT NULL,
    status                varchar(16)  NOT NULL,
    createdby             varchar(64)  DEFAULT NULL,
    createddate           timestamp    DEFAULT CURRENT_TIMESTAMP,
    activateddate         timestamp    DEFAULT NULL,
    retireddate           timestamp    DEFAULT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_brainid_signing_keys_instid_purpose_name
        UNIQUE (instid, purpose, name)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_signing_keys_instid_purpose_active
    ON brainid_signing_keys (instid, purpose)
    WHERE status = 'active';

CREATE INDEX IF NOT EXISTS idx_brainid_signing_keys_instid_purpose_status
    ON brainid_signing_keys (instid, purpose, status);