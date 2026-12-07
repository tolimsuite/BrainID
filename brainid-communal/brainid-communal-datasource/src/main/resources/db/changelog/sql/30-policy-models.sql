CREATE TABLE IF NOT EXISTS brainid_policy_models
(
    id           varchar(45)  NOT NULL,
    instid       varchar(45)  NOT NULL,
    name         varchar(128) NOT NULL,
    modeltext    text         NOT NULL,
    status       smallint     NOT NULL DEFAULT 1,
    isdefault    smallint     NOT NULL DEFAULT 0,
    createdby    varchar(45)  DEFAULT NULL,
    createddate  timestamp    DEFAULT CURRENT_TIMESTAMP,
    modifiedby   varchar(45)  DEFAULT NULL,
    modifieddate timestamp    DEFAULT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_brainid_policy_models_name UNIQUE (instid, name)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_policy_models_isdefault
    ON brainid_policy_models (instid)
    WHERE isdefault = 1;

CREATE TABLE IF NOT EXISTS brainid_policy_adapters
(
    id          varchar(45)  NOT NULL,
    instid      varchar(45)  NOT NULL,
    name        varchar(128) NOT NULL,
    type        varchar(32)  NOT NULL,
    tablename   varchar(64)  NOT NULL,
    status      smallint     NOT NULL DEFAULT 1,
    createdby   varchar(45)  DEFAULT NULL,
    createddate timestamp    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_brainid_policy_adapters_name UNIQUE (instid, name)
);