CREATE TABLE IF NOT EXISTS brainid_upstream_oidc_idps
(
    id                      varchar(45)   NOT NULL,
    instid                  varchar(45)   NOT NULL,
    name                    varchar(100)  NOT NULL,
    issuer                  varchar(512)  NOT NULL,
    clientid                varchar(255)  NOT NULL,
    clientsecret_ciphertext text          NOT NULL,
    scopes                  varchar(500)  DEFAULT 'openid profile email',
    authorizationendpoint   varchar(1024) DEFAULT NULL,
    tokenendpoint           varchar(1024) DEFAULT NULL,
    userinfoendpoint        varchar(1024) DEFAULT NULL,
    jwksuri                 varchar(1024) DEFAULT NULL,
    attributemapping        text,
    jitenabled              smallint      DEFAULT 0,
    status                  smallint      DEFAULT 1,
    createdby               varchar(45)   DEFAULT NULL,
    createddate             timestamp     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_upstream_oidc_idps_instid_status
    ON brainid_upstream_oidc_idps (instid, status);