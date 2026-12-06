CREATE TABLE IF NOT EXISTS brainid_upstream_saml_idps
(
    id               varchar(45)   NOT NULL,
    instid           varchar(45)   NOT NULL,
    name             varchar(100)  NOT NULL,
    entityid         varchar(255)  NOT NULL,
    oauthurl           varchar(1024) NOT NULL,
    slourl           varchar(1024) DEFAULT NULL,
    signingcert      text          NOT NULL,
    nameidformat     varchar(255)  NOT NULL,
    attributemapping text          NOT NULL,
    jitenabled       smallint      DEFAULT 0,
    status           smallint      DEFAULT 1,
    createdby        varchar(64)   DEFAULT NULL,
    createddate      timestamp     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_upstream_saml_idps_instid
    ON brainid_upstream_saml_idps (instid);

CREATE INDEX IF NOT EXISTS idx_brainid_upstream_saml_idps_instid_entityid
    ON brainid_upstream_saml_idps (instid, entityid);