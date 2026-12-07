CREATE TABLE IF NOT EXISTS brainid_identity_verifications
(
    id          varchar(45)   NOT NULL,
    instid      varchar(45)   NOT NULL,
    userid      varchar(45)   NOT NULL,
    type        varchar(16)   NOT NULL,
    provider    varchar(64)   NOT NULL,
    status      varchar(16)   NOT NULL,
    score       numeric(5, 4) DEFAULT NULL,
    reference   varchar(128)  DEFAULT NULL,
    detail      varchar(512)  DEFAULT NULL,
    createdby   varchar(64)   DEFAULT NULL,
    createddate timestamp     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_identity_verifications_instid_userid_type
    ON brainid_identity_verifications (instid, userid, type);

CREATE INDEX IF NOT EXISTS idx_brainid_identity_verifications_reference
    ON brainid_identity_verifications (reference);