CREATE TABLE IF NOT EXISTS brainid_oauth_device_codes
(
    id               varchar(45)   NOT NULL,
    instid           varchar(45)   DEFAULT NULL,
    clientid         varchar(45)   NOT NULL,
    devicecode       varchar(128)  NOT NULL,
    usercode         varchar(128)  NOT NULL,
    scopes           varchar(1000) DEFAULT NULL,
    userid           varchar(45)   DEFAULT NULL,
    status           varchar(16)   NOT NULL,
    interval_seconds integer       NOT NULL DEFAULT 5,
    expires          timestamp     NOT NULL,
    lastpoll         timestamp     DEFAULT NULL,
    createddate      timestamp     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_oauth_device_codes_devicecode
    ON brainid_oauth_device_codes (devicecode);

CREATE INDEX IF NOT EXISTS idx_brainid_oauth_device_codes_usercode
    ON brainid_oauth_device_codes (usercode);

CREATE INDEX IF NOT EXISTS idx_brainid_oauth_device_codes_userid
    ON brainid_oauth_device_codes (userid);

CREATE TABLE IF NOT EXISTS brainid_oauth_ciba
(
    id               varchar(45)   NOT NULL,
    instid           varchar(45)   DEFAULT NULL,
    clientid         varchar(45)   NOT NULL,
    authreqid        varchar(128)  NOT NULL,
    userid           varchar(45)   DEFAULT NULL,
    scopes           varchar(1000) DEFAULT NULL,
    binding_message  varchar(255)  DEFAULT NULL,
    status           varchar(16)   NOT NULL,
    interval_seconds integer       NOT NULL DEFAULT 5,
    expires          timestamp     NOT NULL,
    lastpoll         timestamp     DEFAULT NULL,
    createddate      timestamp     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_oauth_ciba_authreqid
    ON brainid_oauth_ciba (authreqid);

CREATE INDEX IF NOT EXISTS idx_brainid_oauth_ciba_userid
    ON brainid_oauth_ciba (userid);

CREATE TABLE IF NOT EXISTS brainid_oauth_par
(
    id          varchar(45)  NOT NULL,
    instid      varchar(45)  DEFAULT NULL,
    clientid    varchar(45)  NOT NULL,
    requesturi  varchar(255) NOT NULL,
    parameters  jsonb        NOT NULL,
    expires     timestamp    NOT NULL,
    consumed    boolean      NOT NULL DEFAULT false,
    createddate timestamp    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_brainid_oauth_par_requesturi UNIQUE (requesturi)
);

CREATE INDEX IF NOT EXISTS idx_brainid_oauth_par_expires
    ON brainid_oauth_par (expires);

CREATE INDEX IF NOT EXISTS idx_brainid_oauth_par_clientid
    ON brainid_oauth_par (clientid);